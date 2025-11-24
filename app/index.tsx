
"use client"

import React, { useState } from 'react';
import Navbar from '@/components/ui/navbar';
import FileUploadZip from '@/components/ui/file-upload-zip';
import FileUploadIndividual from '@/components/ui/file-upload-individual';
import ResultsTable from '@/components/results-table';
import LoadingIndicator from '@/components/ui/loading-indicator';
import {
    extractFilesFromZip,
    findNonFollowers,
    findNonFollowing,
    parseFollowers,
    parseFollowing,
    readFileAsJSON,
    readFileAsText,
    parseInstagramHTML,
    removeDuplicatesByUsername
} from '@/utils/instagram';
// import { getUserInfo } from '@/utils/userInfo';
import { UserData, ViewMode } from '@/types/instagram';

// import { useIsMobile } from '@/hooks/use-mobile';
import { Card } from '@/components/ui/card';
import { toast } from 'sonner';

const Index = () => {
    const [uploadMode, setUploadMode] = useState<'zip' | 'individual'>('zip');
    const [nonFollowers, setNonFollowers] = useState<UserData[] | null>(null);
    const [nonFollowing, setNonFollowing] = useState<UserData[] | null>(null);
    const [viewMode, setViewMode] = useState<ViewMode>('non-followers');
    const [isProcessing, setIsProcessing] = useState(false);
    // const isMobile = useIsMobile();

    // useEffect(() => {
    //     const fetchUserInfo = async () => {
    //         const userInfo = await getUserInfo();
    //         if (userInfo) {
    //             console.log("User Info:", userInfo);

    //             // Simpan ke localStorage untuk analisis sederhana
    //             const existingData = localStorage.getItem('user_visits');
    //             const visits = existingData ? JSON.parse(existingData) : [];
    //             visits.push(userInfo);
    //             localStorage.setItem('user_visits', JSON.stringify(visits));

    //             // Log analytics summary
    //             console.log("Total visits:", visits.length);
    //             console.log("Unique countries:", [...new Set(visits.map((v: any) => v.country))]);
    //             console.log("Mobile vs Desktop:", {
    //                 mobile: visits.filter((v: any) => v.device === 'Mobile').length,
    //                 desktop: visits.filter((v: any) => v.device === 'Desktop').length
    //             });
    //         }
    //     };

    //     fetchUserInfo();
    // }, []);

    const handleReset = () => {
        setNonFollowers(null);
        setNonFollowing(null);
    };

    const processFiles = async (followersFiles: File[], followingFile: File, format: 'json' | 'html' = 'json') => {
        try {
            setIsProcessing(true);

            let followers: UserData[] = [];
            let following: UserData[] = [];

            if (format === 'html') {
                // Read and parse all followers files as HTML
                const followersContentArray = await Promise.all(
                    followersFiles.map(async file => readFileAsText(file))
                );

                // Read following file as HTML
                const followingContent = await readFileAsText(followingFile);

                // Parse HTML data
                const allFollowers = followersContentArray.flatMap(html => parseInstagramHTML(html));
                followers = removeDuplicatesByUsername(allFollowers);

                following = parseInstagramHTML(followingContent);
            } else {
                // Read and parse all followers files as JSON
                const followersDataArray = await Promise.all(
                    followersFiles.map(async file => readFileAsJSON(file))
                );

                // Read following file as JSON
                const followingData = await readFileAsJSON(followingFile);

                // Parse JSON data - merge all followers data from multiple files
                followers = parseFollowers(followersDataArray);
                following = parseFollowing(followingData);
            }

            // Find non-followers and non-following
            const nonFollowersList = findNonFollowers(following, followers);
            const nonFollowingList = findNonFollowing(following, followers);

            setNonFollowers(nonFollowersList);
            setNonFollowing(nonFollowingList);

            toast.success("Analysis Complete", {
                description: `Found ${nonFollowersList.length} accounts that don't follow you back and ${nonFollowingList.length} accounts you don't follow back`,
            });
        } catch (error) {
            console.error("Processing error:", error);
            toast.error("Error Processing Files", {
                description: error instanceof Error ? error.message : "Unknown error occurred",
            });
        } finally {
            setIsProcessing(false);
        }
    };

    const handleZipUploaded = async (zipFile: File) => {
        try {
            setIsProcessing(true);

            const { followersFiles, followingFile, format } = await extractFilesFromZip(zipFile);

            if (followersFiles.length === 0 || !followingFile) {
                throw new Error("Required files not found in the ZIP archive");
            }

            await processFiles(followersFiles, followingFile, format);
        } catch (error) {
            console.error("ZIP processing error:", error);
            toast.error("Error Processing ZIP", {
                description: error instanceof Error ? error.message : "Unknown error occurred",
            });
            setIsProcessing(false);
        }
    };

    const handleFilesUploaded = async (followersFiles: File[], followingFile: File) => {
        // Detect format based on file extension
        const isHtml = followingFile.name.toLowerCase().endsWith('.html');
        await processFiles(followersFiles, followingFile, isHtml ? 'html' : 'json');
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
        <div className="min-h-screen bg-slate-100">
            <Navbar uploadMode={uploadMode} setUploadMode={setUploadMode} />

            <main className="container mx-auto px-4 py-4 md:py-4">
                <Card className="max-w-4xl mx-auto py-4 md:py-6 px-4">
                    {nonFollowers === null && (
                        <div className="text-center">
                            <h2 className="text-xl md:text-2xl font-bold mb-2">
                                Instagram Mutual Detector
                            </h2>
                            <p className="text-muted-foreground text-sm md:text-base max-w-2xl mx-auto">
                                Find out which Instagram accounts you follow that don&apos;t follow you back.
                                Upload your Instagram data export files to get started.
                            </p>
                        </div>
                    )}

                    <div className={`bg-white rounded-lg overflow-hidden ${nonFollowers !== null ? 'p-0' : 'p-0 md:p-0'}`}>
                        {renderContent()}
                    </div>
                    <footer className="text-center text-xs md:text-sm text-muted-foreground">
                        <p>Instagram Mutual Detector</p>
                        <p className="mt-1">
                            Created by <a href="https://instagram.com/gilang.wib" target="_blank" rel="noopener noreferrer" className="text-primary hover:underline">@gilang.wib</a>
                        </p>
                        <p className="mt-1">Your data is processed locally and never leaves your device.</p>
                    </footer>
                </Card>
            </main>

        </div>
    );
};

export default Index;
