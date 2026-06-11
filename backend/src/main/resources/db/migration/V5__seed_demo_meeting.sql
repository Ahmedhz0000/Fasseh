-- Seed the default demo meeting with ID 1
INSERT INTO meetings (id, title, status, language, started_at, created_at)
SELECT 1, 'Weekly Engineering Sync-Up', 'ACTIVE', 'en', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM meetings WHERE id = 1);
