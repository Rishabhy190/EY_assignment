-- app_user.team_id -> team and team.manager_id -> app_user form a cycle. Checking the user->team
-- foreign key at COMMIT (instead of per statement) lets a team and its members be created in one
-- transaction regardless of insert order (Hibernate batches inserts per table).
-- A new migration rather than an edit of V1: applied migrations are immutable.
alter table app_user drop constraint fk_user_team;
alter table app_user add constraint fk_user_team foreign key (team_id) references team (id)
    deferrable initially deferred;
