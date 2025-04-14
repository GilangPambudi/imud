
import React, { useCallback, useState } from 'react';
import { Upload, X, FileJson } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardFooter, CardHeader, CardTitle } from '@/components/ui/card';
import { useToast } from '@/hooks/use-toast';
import { useIsMobile } from '@/hooks/use-mobile';

interface FileUploadIndividualProps {
  onFilesUploaded: (followersFile: File, followingFile: File) => void;
}

const FileUploadIndividual: React.FC<FileUploadIndividualProps> = ({ onFilesUploaded }) => {
  const [followersFile, setFollowersFile] = useState<File | null>(null);
  const [followingFile, setFollowingFile] = useState<File | null>(null);
  const { toast } = useToast();
  const isMobile = useIsMobile();

  const validateAndSetFile = (file: File, fileType: 'followers' | 'following') => {
    if (file.type !== 'application/json' && !file.name.endsWith('.json')) {
      toast({
        title: "Invalid file type",
        description: "Please upload JSON files from Instagram data export",
        variant: "destructive",
      });
      return;
    }

    if (fileType === 'followers') {
      setFollowersFile(file);
    } else {
      setFollowingFile(file);
    }
  };

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>, fileType: 'followers' | 'following') => {
    if (e.target.files && e.target.files[0]) {
      validateAndSetFile(e.target.files[0], fileType);
    }
  };

  const clearFile = (fileType: 'followers' | 'following') => {
    if (fileType === 'followers') {
      setFollowersFile(null);
    } else {
      setFollowingFile(null);
    }
  };

  const handleSubmit = () => {
    if (followersFile && followingFile) {
      onFilesUploaded(followersFile, followingFile);
    }
  };

  const renderFileUploadSection = (
    fileType: 'followers' | 'following',
    file: File | null,
    expectedFileName: string
  ) => {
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

    const handleDrop = (e: React.DragEvent) => {
      e.preventDefault();
      e.stopPropagation();

      if (e.dataTransfer.files && e.dataTransfer.files[0]) {
        validateAndSetFile(e.dataTransfer.files[0], fileType);
      }
    };

    return (
      <div
        className="border-2 border-dashed rounded-md p-3 md:p-4 text-center mb-3 md:mb-4"
        onDragEnter={handleDragEnter}
        onDragLeave={handleDragLeave}
        onDragOver={handleDragOver}
        onDrop={handleDrop}
      >
        {file ? (
          <div className="flex items-center justify-between">
            <div className="flex items-center">
              <div className="mr-2 md:mr-3 p-1 md:p-2 bg-gray-100 rounded-md">
                <Upload size={isMobile ? 16 : 18} className="text-gray-500" />
              </div>
              <div className="text-left">
                <p className="text-xs md:text-sm font-medium">{file.name}</p>
                <p className="text-xs text-gray-500">
                  {(file.size / 1024).toFixed(2)} KB
                </p>
              </div>
            </div>
            <button
              onClick={() => clearFile(fileType)}
              className="text-gray-500 hover:text-red-500"
              aria-label="Clear file"
            >
              <X size={isMobile ? 16 : 18} />
            </button>
          </div>
        ) : (
          <div>
            <p className="text-xs md:text-sm font-medium mb-1">
              {fileType === 'followers' ? 'Followers JSON File' : 'Following JSON File'}
            </p>
            <p className="text-xs text-gray-500 mb-2">
              Expected file name: {expectedFileName}
            </p>
            <div>
              <label htmlFor={`${fileType}-upload`} className="inline-block">
                <span className="bg-primary text-white px-2 md:px-3 py-1 md:py-1.5 rounded-md text-xs md:text-sm cursor-pointer hover:bg-primary/90 transition-colors">
                  Select File
                </span>
                <input
                  id={`${fileType}-upload`}
                  type="file"
                  accept=".json"
                  onChange={(e) => handleFileChange(e, fileType)}
                  className="hidden"
                />
              </label>
            </div>
          </div>
        )}
      </div>
    );
  };

  return (
    <Card className="max-w-md mx-auto">
      <CardHeader className="pb-2 md:pb-4">
        <CardTitle className="flex items-center gap-2 text-base md:text-lg">
          <FileJson className="h-4 w-4 md:h-5 md:w-5 text-primary" />
          Upload Individual JSON Files
        </CardTitle>
      </CardHeader>
      <CardContent>
        {renderFileUploadSection(
          'followers',
          followersFile,
          'followers_1.json'
        )}
        {renderFileUploadSection(
          'following',
          followingFile,
          'following.json'
        )}
        <div className="text-xs text-gray-500 mt-2 text-center">
          <p>Files must match Instagram's data export format</p>
        </div>
      </CardContent>
      <CardFooter>
        <Button 
          onClick={handleSubmit} 
          disabled={!followersFile || !followingFile} 
          className="w-full text-xs md:text-sm py-1.5 md:py-2"
        >
          Process Files
        </Button>
      </CardFooter>
    </Card>
  );
};

export default FileUploadIndividual;
