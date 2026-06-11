/* This SQL script creates the 'summaries' table to store generated summaries and related information for meetings. */

CREATE TABLE summaries (
    id            BIGSERIAL PRIMARY KEY,
    meeting_id    BIGINT REFERENCES meetings(id) ON DELETE CASCADE UNIQUE,
    summary_text  TEXT,
    key_decisions TEXT, -- Stored as formatted markdown or JSON structure
    action_items  TEXT, -- Stored as formatted markdown or JSON structure
    risks         TEXT, -- Stored as formatted markdown or JSON structure
    next_steps    TEXT, -- Stored as formatted markdown or JSON structure
    generated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
