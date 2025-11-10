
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
    data.relationships_following.length > 0
    // Removed strict validation since the format can be inconsistent
  );
};

// Parse a single followers JSON file
export const parseFollowersFile = (data: any): UserData[] => {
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

// Parse multiple followers JSON files and merge them
export const parseFollowers = (dataArray: any[]): UserData[] => {
  // Process each file and merge results
  const allFollowers = dataArray.flatMap(data => parseFollowersFile(data));
  
  // Remove duplicates based on username
  const uniqueFollowers = removeDuplicatesByUsername(allFollowers);
  
  return uniqueFollowers;
};

// Helper function to remove duplicate users based on username
const removeDuplicatesByUsername = (users: UserData[]): UserData[] => {
  const uniqueMap = new Map<string, UserData>();
  
  // Add each user to the map, newer timestamps will overwrite older ones
  users.forEach(user => {
    const existingUser = uniqueMap.get(user.username);
    
    // Only overwrite if new timestamp is greater (more recent)
    if (!existingUser || user.timestamp > existingUser.timestamp) {
      uniqueMap.set(user.username, user);
    }
  });
  
  return Array.from(uniqueMap.values());
};

// Parse the following JSON file
export const parseFollowing = (data: any): UserData[] => {
  if (!isValidFollowingData(data)) {
    throw new Error('Invalid following data format');
  }

  return data.relationships_following
    .filter((item: any) => {
      // Filter out items that don't have proper string_list_data or have empty objects
      return item && 
             item.string_list_data && 
             Array.isArray(item.string_list_data) &&
             item.string_list_data.length > 0 &&
             item.string_list_data[0] &&
             (item.string_list_data[0].value || item.title);
    })
    .map((item: any) => {
      const following = item.string_list_data[0];
      
      // Use title as fallback if value is missing
      const username = following.value || item.title || 'unknown';
      
      return {
        username: username,
        href: following.href || `https://www.instagram.com/${username}`,
        timestamp: following.timestamp || 0,
        formattedDate: formatTimestamp(following.timestamp || 0)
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
  followersFiles: File[]; 
  followingFile: File | null;
}> => {
  const JSZip = (await import("jszip")).default;
  
  try {
    const zip = await JSZip.loadAsync(zipFile);
    const files = Object.values(zip.files).filter(file => !file.dir);
    
    // Log the files for debugging
    console.log("Files in ZIP:", files.map(f => f.name));
    
    const followersFiles: File[] = [];
    let followingFile: File | null = null;
    
    for (const file of files) {
      const content = await file.async("blob");
      const fileName = file.name.split('/').pop()?.toLowerCase() || '';
      
      // Check for any JSON file with "followers_" in the name or specific followers files
      if (fileName.includes('followers_') && fileName.endsWith('.json')) {
        followersFiles.push(new File([content], fileName, { type: "application/json" }));
      } 
      // Look for "following.json" anywhere in the path
      else if (fileName === 'following.json') {
        followingFile = new File([content], "following.json", { type: "application/json" });
      }
    }
    
    console.log("Found followers files:", followersFiles.length);
    console.log("Found following file:", followingFile ? "yes" : "no");
    
    if (followersFiles.length === 0) {
      throw new Error("No followers JSON files found in ZIP. Instagram data export should contain files named 'followers_*.json'.");
    }
    
    if (!followingFile) {
      // Additional debugging to help identify the issue
      console.log("All filenames:", files.map(f => {
        const parts = f.name.split('/');
        return parts[parts.length - 1];
      }));
      throw new Error("Following JSON file not found in ZIP. Instagram data export should contain a file named 'following.json'.");
    }
    
    return { followersFiles, followingFile };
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
