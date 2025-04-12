
// Instagram data types
export interface InstagramFollower {
  string_list_data: FollowerStringListData[];
}

export interface FollowerStringListData {
  href: string;
  value: string;
  timestamp: number;
}

export interface InstagramFollowing {
  relationships_following: {
    string_list_data: FollowingStringListData[];
  };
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
