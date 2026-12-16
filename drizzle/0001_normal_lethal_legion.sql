ALTER TABLE `snapshots` ADD `expected_followers` int DEFAULT 0 NOT NULL;--> statement-breakpoint
ALTER TABLE `snapshots` ADD `expected_following` int DEFAULT 0 NOT NULL;--> statement-breakpoint
ALTER TABLE `snapshots` ADD `status` enum('running','done','failed') DEFAULT 'done' NOT NULL;--> statement-breakpoint
ALTER TABLE `snapshots` ADD `complete` boolean DEFAULT false NOT NULL;--> statement-breakpoint
ALTER TABLE `snapshots` ADD `phase` varchar(255) DEFAULT '' NOT NULL;--> statement-breakpoint
ALTER TABLE `snapshots` ADD `error` varchar(255);--> statement-breakpoint
ALTER TABLE `snapshots` ADD `updated_at` timestamp DEFAULT (now()) NOT NULL ON UPDATE CURRENT_TIMESTAMP;