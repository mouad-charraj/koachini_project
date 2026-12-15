-- Coach/athlete chat (FIT-092). Allowed only between an athlete and their coach (see MessageService).
CREATE TABLE messages (
    id           uuid PRIMARY KEY,
    sender_id    uuid          NOT NULL,
    recipient_id uuid          NOT NULL,
    body         varchar(2000) NOT NULL,
    created_at   timestamptz   NOT NULL,
    read_at      timestamptz
);
CREATE INDEX messages_pair_idx ON messages (sender_id, recipient_id, created_at);
CREATE INDEX messages_unread_idx ON messages (recipient_id) WHERE read_at IS NULL;
