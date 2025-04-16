import { 
  InstagramFollower, 
  InstagramFollowing, 
  UserData,
  FollowerStringListData,
  FollowingStringListData
} from "@/types/instagram";

// Validate followers data structure
const isValidFollowersData = (data: any): data is InstagramFollower => {
  return (
    Array.isArray(data) && 
    data.every((item: any) => 
      item && 
      Array.isArray(item.string_list_data) && 
      item.string_list_data.length > 0 &&
      item.string_list_data.every((stringItem: any) =>
        stringItem && 
        typeof stringItem.value === 'string' && 
        typeof stringItem.href === 'string' && 
        typeof stringItem.timestamp === 'number'
      )
    )
  );
};

// Validate following data structure
const isValidFollowingData = (data: any): data is InstagramFollowing => {
  return (
    data && 
    data.relationships_following && 
    Array.isArray(data.relationships_following) && 
    data.relationships_following.every((item: any) => 
      item && 
      Array.isArray(item.string_list_data) && 
      item.string_list_data.length > 0 &&
      item.string_list_data.every((stringItem: any) =>
        stringItem && 
        typeof stringItem.value === 'string' && 
        typeof stringItem.href === 'string' && 
        typeof stringItem.timestamp === 'number'
      )
    )
  );
};

// Parse the followers JSON file
export const parseFollowers = (data: any): UserData[] => {
  if (!isValidFollowersData(data)) {
    throw new Error('Invalid followers data format');
  }

  return data.map((item: any) => {
    const follower = item.string_list_data[0];
    return {
      username: follower.value,
      href: follower.href,
      timestamp: follower.timestamp,
      formattedDate: formatTimestamp(follower.timestamp)
    };
  });
};

// Parse the following JSON file
export const parseFollowing = (data: any): UserData[] => {
  if (!isValidFollowingData(data)) {
    throw new Error('Invalid following data format');
  }

  return data.relationships_following.map((item: any) => {
    const following = item.string_list_data[0];
    return {
      username: following.value,
      href: following.href,
      timestamp: following.timestamp,
      formattedDate: formatTimestamp(following.timestamp)
    };
  });
};

// Find users who are not following back
export const findNonFollowers = (following: UserData[], followers: UserData[]): UserData[] => {
  const followerUsernames = new Set(followers.map(follower => follower.username));
  return following.filter(user => !followerUsernames.has(user.username));
};

// Find users who you don't follow back
export const findNonFollowing = (following: UserData[], followers: UserData[]): UserData[] => {
  const followingUsernames = new Set(following.map(user => user.username));
  return followers.filter(user => !followingUsernames.has(user.username));
};

// Format timestamp to a human-readable date
export const formatTimestamp = (timestamp: number): string => {
  const date = new Date(timestamp * 1000);
  return date.toLocaleDateString("en-US", {
    year: "numeric",
    month: "short",
    day: "numeric"
  });
};

// Extract files from a ZIP archive
export const extractFilesFromZip = async (zipFile: File): Promise<{ 
  followersFile: File | null; 
  followingFile: File | null;
}> => {
  const JSZip = (await import("jszip")).default;
  
  try {
    const zip = await JSZip.loadAsync(zipFile);
    const files = Object.values(zip.files).filter(file => !file.dir);
    
    let followersFile: File | null = null;
    let followingFile: File | null = null;
    
    for (const file of files) {
      const content = await file.async("blob");
      
      // Look specifically for the Instagram data export structure
      if (file.name.includes("followers_1.json") || 
          file.name.includes("connections/followers_and_following/followers_1.json")) {
        followersFile = new File([content], "followers_1.json", { type: "application/json" });
      } else if (file.name.includes("following.json") || 
                file.name.includes("connections/followers_and_following/following.json")) {
        followingFile = new File([content], "following.json", { type: "application/json" });
      }
    }
    
    if (!followersFile || !followingFile) {
      throw new Error("Required Instagram data files not found in ZIP. Please ensure the ZIP contains followers_1.json and following.json files.");
    }
    
    return { followersFile, followingFile };
  } catch (error) {
    console.error("Error extracting ZIP:", error);
    throw new Error(error instanceof Error ? error.message : "Failed to extract files from ZIP");
  }
};

// Read file as JSON
export const readFileAsJSON = async (file: File): Promise<any> => {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    
    reader.onload = (event) => {
      try {
        const json = JSON.parse(event.target?.result as string);
        resolve(json);
      } catch (error) {
        reject(new Error("Invalid JSON file. Please ensure you're uploading proper Instagram data export files."));
      }
    };
    
    reader.onerror = () => reject(new Error("Failed to read file"));
    reader.readAsText(file);
  });
};
