CREATE TABLE `snapshot_users` (
	`snapshot_id` bigint unsigned NOT NULL,
	`ig_user_id` varchar(32) NOT NULL,
	`username` varchar(30) NOT NULL,
	`full_name` varchar(255) NOT NULL DEFAULT '',
	`pic` text NOT NULL,
	`verified` boolean NOT NULL DEFAULT false,
	`follower` boolean NOT NULL,
	`following` boolean NOT NULL,
	CONSTRAINT `snapshot_users_snapshot_id_ig_user_id_pk` PRIMARY KEY(`snapshot_id`,`ig_user_id`)
);
--> statement-breakpoint
CREATE TABLE `snapshots` (
	`id` serial AUTO_INCREMENT NOT NULL,
	`ig_user_id` varchar(32) NOT NULL,
	`username` varchar(30) NOT NULL,
	`full_name` varchar(255) NOT NULL DEFAULT '',
	`pic` text NOT NULL,
	`verified` boolean NOT NULL DEFAULT false,
	`followers_count` int NOT NULL,
	`following_count` int NOT NULL,
	`created_at` timestamp NOT NULL DEFAULT (now()),
	CONSTRAINT `snapshots_id` PRIMARY KEY(`id`)
);
--> statement-breakpoint
ALTER TABLE `snapshot_users` ADD CONSTRAINT `snapshot_users_snapshot_id_snapshots_id_fk` FOREIGN KEY (`snapshot_id`) REFERENCES `snapshots`(`id`) ON DELETE cascade ON UPDATE no action;--> statement-breakpoint
CREATE INDEX `snapshots_ig_user_created` ON `snapshots` (`ig_user_id`,`created_at`);