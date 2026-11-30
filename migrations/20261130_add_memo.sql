-- Run once for installations that apply migrations manually.
-- Normal application startup also adds this column when absent.
ALTER TABLE todos ADD COLUMN memo TEXT NULL;
