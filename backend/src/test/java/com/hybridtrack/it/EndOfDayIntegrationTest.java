package com.hybridtrack.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.hybridtrack.attendance.AttendanceSession;
import com.hybridtrack.attendance.AttendanceSessionRepository;
import com.hybridtrack.attendance.DailyAttendance;
import com.hybridtrack.attendance.DailyAttendanceRepository;
import com.hybridtrack.attendance.EndOfDayJob;
import com.hybridtrack.attendance.domain.DailyStatus;
import com.hybridtrack.attendance.domain.ReviewStatus;
import com.hybridtrack.attendance.domain.WorkMode;
import com.hybridtrack.integrity.domain.TrustLevel;
import com.hybridtrack.office.OfficeService;
import com.hybridtrack.org.Role;
import com.hybridtrack.org.User;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

class EndOfDayIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    EndOfDayJob job;
    @Autowired
    OfficeService offices;
    @Autowired
    AttendanceSessionRepository sessions;
    @Autowired
    DailyAttendanceRepository daily;
    @Autowired
    TransactionTemplate tx;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void finalisingADayClosesOpenSessionsAtLastPingAndMarksAbsentees() {
        // a Wednesday in the past (a working day)
        LocalDate day = LocalDate.now().minusWeeks(1).with(TemporalAdjusters.nextOrSame(DayOfWeek.WEDNESDAY));
        User present = fixtures.createUser("eod-present-" + System.nanoTime(), Role.EMPLOYEE, null);
        User absent = fixtures.createUser("eod-absent-" + System.nanoTime(), Role.EMPLOYEE, null);
        backdate(present, absent);

        Instant start = day.atTime(9, 20).atZone(offices.getOffice(TestFixtures.BENGALURU).zoneId()).toInstant();
        AttendanceSession open = new AttendanceSession(present.getId(), day, WorkMode.WFO, TestFixtures.BENGALURU,
                start, TrustLevel.HIGH, ReviewStatus.NOT_REQUIRED);
        open.heartbeat(start.plus(Duration.ofHours(3))); // app last seen at 12:20, never checked out
        tx.executeWithoutResult(s -> sessions.save(open));

        tx.execute(s -> job.finalizeDay(offices.getOffice(TestFixtures.BENGALURU), day));
        tx.execute(s -> job.finalizeDay(offices.getOffice(TestFixtures.BENGALURU), day)); // idempotent

        DailyAttendance presentDay = daily.findById(new DailyAttendance.Key(present.getId(), day)).orElseThrow();
        assertThat(presentDay.getStatus()).isEqualTo(DailyStatus.WFO);
        assertThat(presentDay.getWorkedMinutes()).isEqualTo(180); // verified presence only
        assertThat(sessions.findById(open.getId()).orElseThrow().getEndedAt()).isEqualTo(start.plus(Duration.ofHours(3)));

        DailyAttendance absentDay = daily.findById(new DailyAttendance.Key(absent.getId(), day)).orElseThrow();
        assertThat(absentDay.getStatus()).isEqualTo(DailyStatus.ABSENT);
    }

    /** Users created "now" are not expected on past days, so move their creation date back. */
    private void backdate(User... users) {
        for (User u : users) {
            jdbc.update("update app_user set created_at = created_at - interval '60 days' where id = ?", u.getId());
        }
    }
}
