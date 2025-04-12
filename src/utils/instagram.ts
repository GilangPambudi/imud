
import { 
  InstagramFollower, 
  InstagramFollowing, 
  UserData 
} from "@/types/instagram";

// Parse the followers JSON file
export const parseFollowers = (data: InstagramFollower): UserData[] => {
  return data.string_list_data.map(follower => ({
    username: follower.value,
    href: follower.href,
    timestamp: follower.timestamp,
    formattedDate: formatTimestamp(follower.timestamp)
  }));
};

// Parse the following JSON file
export const parseFollowing = (data: InstagramFollowing): UserData[] => {
  return data.relationships_following.string_list_data.map(following => ({
    username: following.value,
    href: following.href,
    timestamp: following.timestamp,
    formattedDate: formatTimestamp(following.timestamp)
  }));
};

// Find users who are not following back
export const findNonFollowers = (following: UserData[], followers: UserData[]): UserData[] => {
  const followerUsernames = new Set(followers.map(follower => follower.username));
  
  return following.filter(user => !followerUsernames.has(user.username));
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
      
      if (file.name.includes("followers_1.json")) {
        followersFile = new File([content], "followers_1.json", { type: "application/json" });
      } else if (file.name.includes("following.json")) {
        followingFile = new File([content], "following.json", { type: "application/json" });
      }
    }
    
    return { followersFile, followingFile };
  } catch (error) {
    console.error("Error extracting ZIP:", error);
    throw new Error("Failed to extract files from ZIP");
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
        reject(new Error("Invalid JSON file"));
      }
    };
    
    reader.onerror = () => reject(new Error("Failed to read file"));
    reader.readAsText(file);
  });
};
