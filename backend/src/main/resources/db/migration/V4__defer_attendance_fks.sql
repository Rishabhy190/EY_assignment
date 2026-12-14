-- Attendance aggregates reference each other by id (no JPA associations), so Hibernate cannot know
-- that an attendance_event depends on the attendance_session created in the same transaction.
-- With hibernate.order_inserts, inserts are grouped per table in first-seen order: a ping that closes
-- a WFH session (queues a CHECK_OUT event) and then opens an office session would insert the new
-- CHECK_IN event before its session and violate the FK.
-- Checking these cross-aggregate keys at COMMIT keeps integrity while making insert order irrelevant.
alter table attendance_event alter constraint attendance_event_session_id_fkey deferrable initially deferred;
alter table integrity_alert alter constraint integrity_alert_session_id_fkey deferrable initially deferred;
alter table integrity_alert alter constraint integrity_alert_event_id_fkey deferrable initially deferred;
