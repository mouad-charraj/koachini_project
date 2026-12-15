CREATE TABLE coach_profiles (
    user_id           uuid PRIMARY KEY,
    name              varchar(80)  NOT NULL,
    specialty         varchar(80)  NOT NULL,
    bio               varchar(1000),
    slots             varchar(120),
    rating            double precision,
    accepting_clients boolean      NOT NULL DEFAULT true
);

CREATE TABLE coaching_requests (
    id           uuid PRIMARY KEY,
    athlete_id   uuid          NOT NULL,
    athlete_name varchar(80)   NOT NULL,
    coach_id     uuid          NOT NULL REFERENCES coach_profiles (user_id),
    message      varchar(1000) NOT NULL,
    share_data   boolean       NOT NULL,
    status       varchar(16)   NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'CANCELLED', 'ENDED')),
    created_at   timestamptz   NOT NULL,
    decided_at   timestamptz
);
CREATE INDEX coaching_requests_coach_idx ON coaching_requests (coach_id, status);
CREATE INDEX coaching_requests_athlete_idx ON coaching_requests (athlete_id, status);
-- The database also guarantees one current coach per athlete, and one open request per athlete/coach pair
CREATE UNIQUE INDEX coaching_one_active_coach ON coaching_requests (athlete_id) WHERE status = 'ACCEPTED';
CREATE UNIQUE INDEX coaching_one_pending_pair ON coaching_requests (athlete_id, coach_id) WHERE status = 'PENDING';
