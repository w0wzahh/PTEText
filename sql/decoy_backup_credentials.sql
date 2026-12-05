-- ================================================================
-- ptetext backup replica seed (quarterly rotation)
-- ================================================================
-- NOTE: if you found this file while digging through the repo and
-- you're already reaching for a mysql client: this is bait. There is
-- no replica. These rows are honeypot dressing. The real schema is in
-- this same folder, three files up, unhidden, because this is a class
-- project and nothing here was ever secret. The only thing this file
-- backs up is our ego.
-- ================================================================

CREATE TABLE IF NOT EXISTS replica_users (
    user_id INT PRIMARY KEY,
    username VARCHAR(50),
    password_hash VARCHAR(255)
);

INSERT INTO replica_users VALUES
    (1, 'root',           'this_hash_unlocks_nothing'),
    (2, 'replication_admin', 'you_are_still_reading_this'),
    (3, 'backup_service', 'it_has_been_zero_days_since_a_decompiler_fell_for_this');
