
import React, { useState, useEffect } from 'react';
import Navbar from '@/components/Navbar';
import FileUploadZip from '@/components/FileUploadZip';
import FileUploadIndividual from '@/components/FileUploadIndividual';
import ResultsTable from '@/components/ResultsTable';
import LoadingIndicator from '@/components/LoadingIndicator';
import { Link } from 'react-router-dom';
import {
  extractFilesFromZip,
  findNonFollowers,
  findNonFollowing,
  parseFollowers,
  parseFollowing,
  readFileAsJSON
} from '@/utils/instagram';
import { getUserInfo } from '@/utils/userInfo';
import { UserData, ViewMode } from '@/types/instagram';
import { useToast } from '@/hooks/use-toast';
import { useIsMobile } from '@/hooks/use-mobile';
import { Card } from '@/components/ui/card';

const Index = () => {
  const [uploadMode, setUploadMode] = useState<'zip' | 'individual'>('zip');
  const [nonFollowers, setNonFollowers] = useState<UserData[] | null>(null);
  const [nonFollowing, setNonFollowing] = useState<UserData[] | null>(null);
  const [viewMode, setViewMode] = useState<ViewMode>('non-followers');
  const [isProcessing, setIsProcessing] = useState(false);
  const { toast } = useToast();
  const isMobile = useIsMobile();

  useEffect(() => {
    const fetchUserInfo = async () => {
      const userInfo = await getUserInfo();
      if (userInfo) {
        console.log("User Info:", userInfo);
        
        // Simpan ke localStorage untuk analisis sederhana
        const existingData = localStorage.getItem('user_visits');
        const visits = existingData ? JSON.parse(existingData) : [];
        visits.push(userInfo);
        localStorage.setItem('user_visits', JSON.stringify(visits));
        
        // Log analytics summary
        console.log("Total visits:", visits.length);
        console.log("Unique countries:", [...new Set(visits.map((v: any) => v.country))]);
        console.log("Mobile vs Desktop:", {
          mobile: visits.filter((v: any) => v.device === 'Mobile').length,
          desktop: visits.filter((v: any) => v.device === 'Desktop').length
        });
      }
    };

    fetchUserInfo();
  }, []);

  const handleReset = () => {
    setNonFollowers(null);
    setNonFollowing(null);
  };

  const processFiles = async (followersFiles: File[], followingFile: File) => {
    try {
      setIsProcessing(true);

      // Read and parse all followers files
      const followersDataArray = await Promise.all(
        followersFiles.map(async file => readFileAsJSON(file))
      );

      // Read following file
      const followingData = await readFileAsJSON(followingFile);

      // Parse JSON data - merge all followers data from multiple files
      const followers = parseFollowers(followersDataArray);
      const following = parseFollowing(followingData);

      // Find non-followers and non-following
      const nonFollowersList = findNonFollowers(following, followers);
      const nonFollowingList = findNonFollowing(following, followers);

      setNonFollowers(nonFollowersList);
      setNonFollowing(nonFollowingList);

      toast({
        title: "Analysis Complete",
        description: `Found ${nonFollowersList.length} accounts that don't follow you back and ${nonFollowingList.length} accounts you don't follow back`,
      });
    } catch (error) {
      console.error("Processing error:", error);
      toast({
        title: "Error Processing Files",
        description: error instanceof Error ? error.message : "Unknown error occurred",
        variant: "destructive",
      });
    } finally {
      setIsProcessing(false);
    }
  };

  const handleZipUploaded = async (zipFile: File) => {
    try {
      setIsProcessing(true);

      const { followersFiles, followingFile } = await extractFilesFromZip(zipFile);

      if (followersFiles.length === 0 || !followingFile) {
        throw new Error("Required files not found in the ZIP archive");
      }

      await processFiles(followersFiles, followingFile);
    } catch (error) {
      console.error("ZIP processing error:", error);
      toast({
        title: "Error Processing ZIP",
        description: error instanceof Error ? error.message : "Unknown error occurred",
        variant: "destructive",
      });
      setIsProcessing(false);
    }
  };

  const handleFilesUploaded = async (followersFiles: File[], followingFile: File) => {
    await processFiles(followersFiles, followingFile);
  };

  const renderContent = () => {
    if (isProcessing) {
      return <LoadingIndicator />;
    }

    if (nonFollowers !== null && nonFollowing !== null) {
      return (
        <ResultsTable
          users={viewMode === 'non-followers' ? nonFollowers : nonFollowing}
          viewMode={viewMode}
          onViewModeChange={setViewMode}
          onReset={handleReset}
        />
      );
    }

    return uploadMode === 'zip' ? (
      <FileUploadZip onZipUploaded={handleZipUploaded} />
    ) : (
      <FileUploadIndividual onFilesUploaded={handleFilesUploaded} />
    );
  };

  return (
    <div className="min-h-screen bg-gray-50">
      <Navbar uploadMode={uploadMode} setUploadMode={setUploadMode} />

      <main className="container mx-auto px-4 py-4 md:py-4">
        <Card className="max-w-4xl mx-auto py-4 md:py-6">
          {nonFollowers === null && (
            <div className="text-center mb-6 md:mb-8 px-2">
              <h2 className="text-xl md:text-2xl font-bold mb-2">
                Instagram Mutual Detector
              </h2>
              <p className="text-gray-600 text-sm md:text-base max-w-2xl mx-auto">
                Find out which Instagram accounts you follow that don't follow you back.
                Upload your Instagram data export files to get started.
              </p>
            </div>
          )}

          <div className={`bg-white rounded-lg overflow-hidden ${nonFollowers !== null ? 'p-0' : 'p-4 md:p-6'}`}>
            {renderContent()}
          </div>
          <footer className="py-4 text-center text-xs md:text-sm text-gray-500">
            <p>Instagram Mutual Detector</p>
            <p className="mt-1">
              Created by <a href="https://instagram.com/gilang.wib" target="_blank" rel="noopener noreferrer" className="text-blue-500 hover:underline">@gilang.wib</a>
            </p>
            <p className="mt-1">Your data is processed locally and never leaves your device.</p>
          </footer>
        </Card>
      </main>

    </div>
  );
};

export default Index;
