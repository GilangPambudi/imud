
import React, { useCallback, useState } from 'react';
import { Upload, X, FileJson } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardFooter, CardHeader, CardTitle } from '@/components/ui/card';
import { useToast } from '@/hooks/use-toast';
import { useIsMobile } from '@/hooks/use-mobile';

interface FileUploadZipProps {
  onZipUploaded: (file: File) => void;
}

const FileUploadZip: React.FC<FileUploadZipProps> = ({ onZipUploaded }) => {
  const [file, setFile] = useState<File | null>(null);
  const [isDragging, setIsDragging] = useState(false);
  const { toast } = useToast();
  const isMobile = useIsMobile();

  const handleDragEnter = useCallback((e: React.DragEvent) => {
    e.preventDefault();
    e.stopPropagation();
    setIsDragging(true);
  }, []);

  const handleDragLeave = useCallback((e: React.DragEvent) => {
    e.preventDefault();
    e.stopPropagation();
    setIsDragging(false);
  }, []);

  const handleDragOver = useCallback((e: React.DragEvent) => {
    e.preventDefault();
    e.stopPropagation();
  }, []);

  const handleDrop = useCallback((e: React.DragEvent) => {
    e.preventDefault();
    e.stopPropagation();
    setIsDragging(false);

    if (e.dataTransfer.files && e.dataTransfer.files[0]) {
      const droppedFile = e.dataTransfer.files[0];
      if (droppedFile.type === 'application/zip' || droppedFile.name.endsWith('.zip')) {
        setFile(droppedFile);
      } else {
        toast({
          title: "Invalid file type",
          description: "Please upload a ZIP file from Instagram data export",
          variant: "destructive",
        });
      }
    }
  }, [toast]);

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    if (e.target.files && e.target.files[0]) {
      const selectedFile = e.target.files[0];
      
      if (selectedFile.type === 'application/zip' || selectedFile.name.endsWith('.zip')) {
        setFile(selectedFile);
      } else {
        toast({
          title: "Invalid file type",
          description: "Please upload a ZIP file from Instagram data export",
          variant: "destructive",
        });
      }
    }
  };

  const handleSubmit = () => {
    if (file) {
      onZipUploaded(file);
    }
  };

  const clearFile = () => {
    setFile(null);
  };

  return (
    <Card className="max-w-md mx-auto">
      <CardHeader className="pb-2 md:pb-4">
        <CardTitle className="flex items-center gap-2 text-base md:text-lg">
          <FileJson className="h-4 w-4 md:h-5 md:w-5 text-primary" />
          Upload Instagram Data ZIP
        </CardTitle>
      </CardHeader>
      <CardContent>
        <div
          className={`border-2 border-dashed rounded-md p-3 md:p-6 text-center ${
            isDragging ? 'border-primary bg-primary/5' : 'border-gray-300'
          }`}
          onDragEnter={handleDragEnter}
          onDragLeave={handleDragLeave}
          onDragOver={handleDragOver}
          onDrop={handleDrop}
        >
          {file ? (
            <div className="flex items-center justify-between">
              <div className="flex items-center">
                <div className="mr-3 md:mr-4 p-1 md:p-2 bg-gray-100 rounded-md">
                  <Upload size={isMobile ? 16 : 20} className="text-gray-500" />
                </div>
                <div className="text-left">
                  <p className="text-xs md:text-sm font-medium">{file.name}</p>
                  <p className="text-xs text-gray-500">
                    {(file.size / 1024 / 1024).toFixed(2)} MB
                  </p>
                </div>
              </div>
              <button
                onClick={clearFile}
                className="text-gray-500 hover:text-red-500"
                aria-label="Clear file"
              >
                <X size={isMobile ? 16 : 20} />
              </button>
            </div>
          ) : (
            <div>
              <Upload
                size={isMobile ? 24 : 32}
                className="mx-auto mb-2 md:mb-4 text-gray-400"
              />
              <p className="text-xs md:text-sm font-medium mb-1">
                Drag and drop your Instagram ZIP file
              </p>
              <p className="text-xs text-gray-500 mb-3 md:mb-4">
                The ZIP should contain "following.json" and "followers_1.json" in the "connections/followers_and_following" directory
              </p>
              <div>
                <label htmlFor="zip-upload" className="inline-block">
                  <span className="bg-primary text-white px-3 md:px-4 py-1.5 md:py-2 rounded-md text-xs md:text-sm cursor-pointer hover:bg-primary/90 transition-colors">
                    Select ZIP File
                  </span>
                  <input
                    id="zip-upload"
                    type="file"
                    accept=".zip"
                    onChange={handleFileChange}
                    className="hidden"
                  />
                </label>
              </div>
            </div>
          )}
        </div>
      </CardContent>
      <CardFooter>
        <Button 
          onClick={handleSubmit} 
          disabled={!file} 
          className="w-full text-xs md:text-sm py-1.5 md:py-2"
        >
          Process ZIP File
        </Button>
      </CardFooter>
    </Card>
  );
};

export default FileUploadZip;
