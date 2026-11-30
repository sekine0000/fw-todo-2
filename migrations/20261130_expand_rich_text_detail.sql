-- Apply to existing MySQL databases before deploying the rich text editor.
ALTER TABLE todos MODIFY COLUMN detail TEXT NULL;
