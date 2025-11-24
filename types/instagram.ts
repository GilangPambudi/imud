

// Instagram data types
export interface InstagramFollowerItem {
  title: string;
  media_list_data: unknown[];
  string_list_data: FollowerStringListData[];
}

export interface InstagramFollower extends Array<InstagramFollowerItem> {}

export interface FollowerStringListData {
  href: string;
  value: string;
  timestamp: number;
}

export interface InstagramFollowingItem {
  title: string;
  media_list_data: unknown[];
  string_list_data: FollowingStringListData[];
}

export interface InstagramFollowing {
  relationships_following: InstagramFollowingItem[];
}

export interface FollowingStringListData {
  href: string;
  value: string;
  timestamp: number;
}

// Processed data types
export interface UserData {
  username: string;
  href: string;
  timestamp: number;
  formattedDate: string;
}

export type SortOrder = "asc" | "desc";
export type SortField = "username" | "timestamp";
export type ViewMode = "non-followers" | "non-following";

