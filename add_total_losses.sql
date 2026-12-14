ALTER TABLE cli_mon.users ADD COLUMN total_losses INT NOT NULL DEFAULT 0 AFTER total_wins;
