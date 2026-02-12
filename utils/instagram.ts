
import { 
  InstagramFollower, 
  InstagramFollowing, 
  UserData
} from "@/types/instagram";

// Clean Instagram URL by converting _u format to standard format
const cleanInstagramUrl = (href: string, username: string): string => {
  // If href uses _u format, convert to standard format
  if (href.includes('/_u/')) {
    return `https://www.instagram.com/${username}`;
  }
  return href;
};

// Validate followers data structure
const isValidFollowersData = (data: unknown): data is InstagramFollower => {
  return (
    Array.isArray(data) && 
    data.every((item: unknown) => 
      item && 
      typeof item === 'object' &&
      'string_list_data' in item &&
      Array.isArray(item.string_list_data) && 
      item.string_list_data.length > 0 &&
      item.string_list_data.every((stringItem: unknown) =>
        stringItem && 
        typeof stringItem === 'object' &&
        'value' in stringItem &&
        'href' in stringItem &&
        'timestamp' in stringItem &&
        typeof stringItem.value === 'string' && 
        typeof stringItem.href === 'string' && 
        typeof stringItem.timestamp === 'number'
      )
    )
  );
};

// Validate following data structure
const isValidFollowingData = (data: unknown): data is InstagramFollowing => {
  return (
    typeof data === 'object' &&
    data !== null &&
    'relationships_following' in data && 
    Array.isArray(data.relationships_following) && 
    data.relationships_following.length > 0
    // Removed strict validation since the format can be inconsistent
  );
};

// Parse a single followers JSON file
export const parseFollowersFile = (data: unknown): UserData[] => {
  if (!isValidFollowersData(data)) {
    throw new Error('Invalid followers data format');
  }

  return data.map((item) => {
    const follower = item.string_list_data[0];
    return {
      username: follower.value,
      href: cleanInstagramUrl(follower.href, follower.value),
      timestamp: follower.timestamp,
      formattedDate: formatTimestamp(follower.timestamp)
    };
  });
};

// Parse multiple followers JSON files and merge them
export const parseFollowers = (dataArray: unknown[]): UserData[] => {
  // Process each file and merge results
  const allFollowers = dataArray.flatMap(data => parseFollowersFile(data));
  
  // Remove duplicates based on username
  const uniqueFollowers = removeDuplicatesByUsername(allFollowers);
  
  return uniqueFollowers;
};

// Helper function to remove duplicate users based on username
export const removeDuplicatesByUsername = (users: UserData[]): UserData[] => {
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
export const parseFollowing = (data: unknown): UserData[] => {
  if (!isValidFollowingData(data)) {
    throw new Error('Invalid following data format');
  }

  return data.relationships_following
    .filter((item: unknown) => {
      // Filter out items that don't have proper string_list_data or have empty objects
      return item && 
             typeof item === 'object' &&
             'string_list_data' in item &&
             Array.isArray(item.string_list_data) &&
             item.string_list_data.length > 0 &&
             item.string_list_data[0] &&
             (('value' in item.string_list_data[0] && item.string_list_data[0].value) || ('title' in item && item.title));
    })
    .map((item: { string_list_data: Array<{ value?: string; href?: string; timestamp?: number }>; title?: string }) => {
      const following = item.string_list_data[0];
      
      // Use title as fallback if value is missing
      const username = following.value || item.title || 'unknown';
      
      return {
        username: username,
        href: cleanInstagramUrl(following.href || `https://www.instagram.com/${username}`, username),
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
  format: 'json' | 'html';
}> => {
  const JSZip = (await import("jszip")).default;
  
  try {
    const zip = await JSZip.loadAsync(zipFile);
    const files = Object.values(zip.files).filter(file => !file.dir);
    
    // Log the files for debugging
    console.log("Files in ZIP:", files.map(f => f.name));
    
    const followersFiles: File[] = [];
    let followingFile: File | null = null;
    let detectedFormat: 'json' | 'html' | null = null;
    
    // First pass: detect format based on available files
    const hasJsonFollowers = files.some(f => f.name.includes('followers_') && f.name.endsWith('.json'));
    const hasHtmlFollowers = files.some(f => f.name.includes('followers_') && f.name.endsWith('.html'));
    
    if (hasJsonFollowers) {
      detectedFormat = 'json';
    } else if (hasHtmlFollowers) {
      detectedFormat = 'html';
    } else {
      // Default or fallback
      detectedFormat = 'json'; 
    }

    console.log("Detected format:", detectedFormat);

    for (const file of files) {
      const content = await file.async("blob");
      const fileName = file.name.split('/').pop()?.toLowerCase() || '';
      const fileExtension = detectedFormat === 'json' ? '.json' : '.html';
      const mimeType = detectedFormat === 'json' ? "application/json" : "text/html";
      
      // Check for followers files
      if (fileName.includes('followers_') && fileName.endsWith(fileExtension)) {
        followersFiles.push(new File([content], fileName, { type: mimeType }));
      } 
      // Look for "following" file
      else if (fileName === `following${fileExtension}`) {
        followingFile = new File([content], `following${fileExtension}`, { type: mimeType });
      }
    }
    
    console.log("Found followers files:", followersFiles.length);
    console.log("Found following file:", followingFile ? "yes" : "no");
    
    if (followersFiles.length === 0) {
      throw new Error(`No followers ${detectedFormat.toUpperCase()} files found in ZIP.`);
    }
    
    if (!followingFile) {
      throw new Error(`Following ${detectedFormat.toUpperCase()} file not found in ZIP.`);
    }
    
    return { followersFiles, followingFile, format: detectedFormat };
  } catch (error) {
    console.error("Error extracting ZIP:", error);
    throw new Error(error instanceof Error ? error.message : "Failed to extract files from ZIP");
  }
};

// Read file as JSON
export const readFileAsJSON = async (file: File): Promise<unknown> => {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    
    reader.onload = (event) => {
      try {
        const json = JSON.parse(event.target?.result as string);
        resolve(json);
      } catch {
        reject(new Error("Invalid JSON file. Please ensure you're uploading proper Instagram data export files."));
      }
    };
    
    reader.onerror = () => reject(new Error("Failed to read file"));
    reader.readAsText(file);
  });
};

// Read file as Text (for HTML)
export const readFileAsText = async (file: File): Promise<string> => {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    
    reader.onload = (event) => {
      resolve(event.target?.result as string);
    };
    
    reader.onerror = () => reject(new Error("Failed to read file"));
    reader.readAsText(file);
  });
};

// Parse HTML content (works for both followers and following as they share structure)
export const parseInstagramHTML = (htmlContent: string): UserData[] => {
  const parser = new DOMParser();
  const doc = parser.parseFromString(htmlContent, "text/html");
  
  // Select all user items
  // Based on the sample: <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder">
  const userItems = doc.querySelectorAll('div.pam._3-95._2ph-._a6-g.uiBoxWhite.noborder');
  const users: UserData[] = [];

  userItems.forEach((item) => {
    try {
      // The structure is usually:
      // <div class="_a6-p">
      //   <div>
      //     <div><a href="...">Username</a></div>
      //     <div>Date</div>
      //   </div>
      // </div>
      
      const contentDiv = item.querySelector('div._a6-p > div');
      if (!contentDiv) return;

      const linkElement = contentDiv.querySelector('a');
      const dateElement = contentDiv.querySelector('div:last-child'); // The date is usually the last div

      if (linkElement && dateElement) {
        const href = linkElement.getAttribute('href') || '';
        let username = linkElement.textContent || '';
        
        // Sometimes the text content is the full URL, extract username if needed
        if (username.startsWith('http')) {
            // Try to extract from href or text
            // href format: https://www.instagram.com/_u/username or https://www.instagram.com/username
            const urlParts = href.split('/');
            // Remove empty strings from split (e.g. trailing slash)
            const cleanParts = urlParts.filter(p => p);
            username = cleanParts[cleanParts.length - 1];
        }

        const dateString = dateElement.textContent || '';
        const timestamp = Date.parse(dateString) / 1000; // Convert to seconds

        if (username && !isNaN(timestamp)) {
          users.push({
            username,
            href: cleanInstagramUrl(href, username),
            timestamp,
            formattedDate: formatTimestamp(timestamp)
          });
        }
      }
    } catch (e) {
      console.warn("Error parsing user item in HTML:", e);
    }
  });

  return users;
};
