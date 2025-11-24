
import React, { useState } from 'react';
import { Upload, X, FileJson } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardFooter, CardHeader, CardTitle } from '@/components/ui/card';
import { toast } from "sonner";
import { useIsMobile } from '@/hooks/use-mobile';

interface FileUploadIndividualProps {
    onFilesUploaded: (followersFiles: File[], followingFile: File) => void;
}

const FileUploadIndividual: React.FC<FileUploadIndividualProps> = ({ onFilesUploaded }) => {
    const [followersFiles, setFollowersFiles] = useState<File[]>([]);
    const [followingFile, setFollowingFile] = useState<File | null>(null);
    const isMobile = useIsMobile();

    const validateAndSetFollowersFile = (file: File) => {
        const isValidJson = file.type === 'application/json' || file.name.endsWith('.json');
        const isValidHtml = file.type === 'text/html' || file.name.endsWith('.html');

        if (!isValidJson && !isValidHtml) {
            toast.error("Invalid file type", {
                description: "Please upload JSON or HTML files from Instagram data export",
            });
            return;
        }

        setFollowersFiles(prev => [...prev, file]);
    };

    const validateAndSetFollowingFile = (file: File) => {
        const isValidJson = file.type === 'application/json' || file.name.endsWith('.json');
        const isValidHtml = file.type === 'text/html' || file.name.endsWith('.html');

        if (!isValidJson && !isValidHtml) {
            toast.error("Invalid file type", {
                description: "Please upload JSON or HTML files from Instagram data export",
            });
            return;
        }

        setFollowingFile(file);
    };

    const handleFollowersFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        if (e.target.files && e.target.files.length > 0) {
            Array.from(e.target.files).forEach(file => {
                validateAndSetFollowersFile(file);
            });
        }
    };

    const handleFollowingFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        if (e.target.files && e.target.files[0]) {
            validateAndSetFollowingFile(e.target.files[0]);
        }
    };

    const removeFollowersFile = (index: number) => {
        setFollowersFiles(prev => prev.filter((_, i) => i !== index));
    };

    const clearFollowingFile = () => {
        setFollowingFile(null);
    };

    const handleSubmit = () => {
        if (followersFiles.length > 0 && followingFile) {
            onFilesUploaded(followersFiles, followingFile);
        }
    };

    const handleFollowersDrop = (e: React.DragEvent) => {
        e.preventDefault();
        e.stopPropagation();

        if (e.dataTransfer.files && e.dataTransfer.files.length > 0) {
            Array.from(e.dataTransfer.files).forEach(file => {
                validateAndSetFollowersFile(file);
            });
        }
    };

    const handleFollowingDrop = (e: React.DragEvent) => {
        e.preventDefault();
        e.stopPropagation();

        if (e.dataTransfer.files && e.dataTransfer.files[0]) {
            validateAndSetFollowingFile(e.dataTransfer.files[0]);
        }
    };

    const handleDragEnter = (e: React.DragEvent) => {
        e.preventDefault();
        e.stopPropagation();
    };

    const handleDragLeave = (e: React.DragEvent) => {
        e.preventDefault();
        e.stopPropagation();
    };

    const handleDragOver = (e: React.DragEvent) => {
        e.preventDefault();
        e.stopPropagation();
    };

    return (
        <Card className="max-w-md mx-auto">
            <CardHeader className="pb-2 md:pb-4">
                <CardTitle className="flex items-center gap-2 text-base md:text-lg">
                    <FileJson className="h-4 w-4 md:h-5 md:w-5 text-primary" />
                    Upload Individual Files
                </CardTitle>
            </CardHeader>
            <CardContent>
                {/* Followers files section */}
                <div className="mb-4">
                    <div className="text-xs md:text-sm font-medium mb-1">
                        Followers Files
                    </div>
                    <div className="text-xs text-gray-500 mb-2">
                        Upload one or more followers files (JSON or HTML)
                    </div>

                    <div
                        className="border-2 border-dashed rounded-md p-3 md:p-4 text-center mb-3"
                        onDragEnter={handleDragEnter}
                        onDragLeave={handleDragLeave}
                        onDragOver={handleDragOver}
                        onDrop={handleFollowersDrop}
                    >
                        <label htmlFor="followers-upload" className="inline-block cursor-pointer">
                            <div className="flex flex-col items-center justify-center py-2">
                                <Upload size={isMobile ? 20 : 24} className="text-gray-400 mb-1" />
                                <span className="bg-primary text-white px-3 py-1.5 rounded-md text-xs md:text-sm hover:bg-primary/90 transition-colors">
                                    Select Followers Files
                                </span>
                            </div>
                            <input
                                id="followers-upload"
                                type="file"
                                accept=".json,.html"
                                onChange={handleFollowersFileChange}
                                className="hidden"
                                multiple
                            />
                        </label>
                    </div>

                    {followersFiles.length > 0 && (
                        <div className="mt-2 space-y-2">
                            {followersFiles.map((file, index) => (
                                <div key={`${file.name}-${index}`} className="flex items-center justify-between bg-gray-50 p-2 rounded-md">
                                    <div className="flex items-center">
                                        <div className="mr-2 md:mr-3 p-1 bg-gray-100 rounded-md">
                                            <FileJson size={isMobile ? 14 : 16} className="text-gray-500" />
                                        </div>
                                        <div className="text-left">
                                            <p className="text-xs md:text-sm font-medium truncate max-w-[180px]">{file.name}</p>
                                            <p className="text-xs text-gray-500">
                                                {(file.size / 1024).toFixed(1)} KB
                                            </p>
                                        </div>
                                    </div>
                                    <button
                                        onClick={() => removeFollowersFile(index)}
                                        className="text-gray-500 hover:text-red-500 p-1 cursor-pointer"
                                        aria-label="Remove file"
                                    >
                                        <X size={isMobile ? 14 : 16} />
                                    </button>
                                </div>
                            ))}
                        </div>
                    )}
                </div>

                {/* Following file section */}
                <div>
                    <div className="text-xs md:text-sm font-medium mb-1">
                        Following File
                    </div>
                    <div className="text-xs text-gray-500 mb-2">
                        Expected file name: following.json or following.html
                    </div>

                    <div
                        className="border-2 border-dashed rounded-md p-3 md:p-4 text-center mb-3"
                        onDragEnter={handleDragEnter}
                        onDragLeave={handleDragLeave}
                        onDragOver={handleDragOver}
                        onDrop={handleFollowingDrop}
                    >
                        {followingFile ? (
                            <div className="flex items-center justify-between">
                                <div className="flex items-center">
                                    <div className="mr-2 md:mr-3 p-1 md:p-2 bg-gray-100 rounded-md">
                                        <Upload size={isMobile ? 16 : 18} className="text-gray-500" />
                                    </div>
                                    <div className="text-left">
                                        <p className="text-xs md:text-sm font-medium">{followingFile.name}</p>
                                        <p className="text-xs text-gray-500">
                                            {(followingFile.size / 1024).toFixed(2)} KB
                                        </p>
                                    </div>
                                </div>
                                <button
                                    onClick={clearFollowingFile}
                                    className="text-gray-500 hover:text-red-500 cursor-pointer"
                                    aria-label="Clear file"
                                >
                                    <X size={isMobile ? 16 : 18} />
                                </button>
                            </div>
                        ) : (
                            <label htmlFor="following-upload" className="inline-block cursor-pointer">
                                <div className="flex flex-col items-center justify-center py-2">
                                    <Upload size={isMobile ? 20 : 24} className="text-gray-400 mb-1" />
                                    <span className="bg-primary text-white px-3 py-1.5 rounded-md text-xs md:text-sm hover:bg-primary/90 transition-colors">
                                        Select Following File
                                    </span>
                                </div>
                                <input
                                    id="following-upload"
                                    type="file"
                                    accept=".json,.html"
                                    onChange={handleFollowingFileChange}
                                    className="hidden"
                                />
                            </label>
                        )}
                    </div>
                </div>

                <div className="text-xs text-gray-500 mt-2 text-center">
                    <p>Files must match Instagram&apos;s data export format</p>
                </div>
            </CardContent>
            <CardFooter>
                <Button
                    onClick={handleSubmit}
                    disabled={followersFiles.length === 0 || !followingFile}
                    className="w-full text-xs md:text-sm py-1.5 md:py-2"
                >
                    Process Files
                </Button>
            </CardFooter>
        </Card>
    );
};

export default FileUploadIndividual;
