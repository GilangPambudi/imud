
// Instagram data types
export interface InstagramFollower {
  string_list_data: StringListData[];
}

export interface StringListData {
  href: string;
  value: string;
  timestamp: number;
}

export interface InstagramFollowing {
  relationships_following: {
    string_list_data: StringListData[];
  };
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
