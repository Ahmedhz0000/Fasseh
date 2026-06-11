/* This SQL script creates the 'meetings' table, which is essential for storing meeting-related data in the transcription application. */

CREATE TABLE meetings (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT REFERENCES users(id) ON DELETE CASCADE,
    title      VARCHAR(255) NOT NULL,
    status     VARCHAR(50)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'COMPLETED', 'ARCHIVED')),
    language   VARCHAR(10)  NOT NULL DEFAULT 'en',
    started_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    ended_at   TIMESTAMPTZ,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
