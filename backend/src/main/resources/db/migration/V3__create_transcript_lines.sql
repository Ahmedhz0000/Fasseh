/* This SQL script creates the 'transcript_lines' table, which stores the transcribed text of meetings along with additional metadata. */

CREATE TABLE transcript_lines (
    id         BIGSERIAL PRIMARY KEY,
    meeting_id BIGINT REFERENCES meetings(id) ON DELETE CASCADE,
    timestamp  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    speaker    VARCHAR(100),
    text       TEXT        NOT NULL,
    confidence DOUBLE PRECISION,
    language   VARCHAR(10)
);

CREATE INDEX idx_transcript_meeting ON transcript_lines(meeting_id);
