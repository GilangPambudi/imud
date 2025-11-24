export const getUserInfo = async () => {
  try {
    // Fetch location data from ipinfo.io
    const response = await fetch("https://ipinfo.io/json?token=d17196f3f34444");
    const locationData = await response.json();

    // Detect device type
    const isMobile = /Mobi|Android/i.test(navigator.userAgent);

    return {
      ip: locationData.ip,
      city: locationData.city,
      region: locationData.region,
      country: locationData.country,
      device: isMobile ? "Mobile" : "Desktop",
      timestamp: new Date().toISOString(),
    };
  } catch (error) {
    console.error("Error fetching user info:", error);
    
    // Return fallback data if API fails
    const isMobile = /Mobi|Android/i.test(navigator.userAgent);
    return {
      ip: "Unknown",
      city: "Unknown", 
      region: "Unknown",
      country: "Unknown",
      device: isMobile ? "Mobile" : "Desktop",
      timestamp: new Date().toISOString(),
    };
  }
};
