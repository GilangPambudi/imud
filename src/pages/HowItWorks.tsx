
import React from 'react';
import { Card } from '@/components/ui/card';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { ArrowDown, Download, FileJson, Search, Upload, Users } from 'lucide-react';
import { Link } from 'react-router-dom';

const HowItWorks = () => {
  return (
    <div className="min-h-screen bg-gray-50">
      <div className="container mx-auto px-4 py-12">
        <div className="max-w-4xl mx-auto">
          <div className="text-center mb-10">
            <h1 className="text-3xl font-bold gradient-text mb-4">How It Works</h1>
            <p className="text-gray-600 max-w-2xl mx-auto">
              Follow these steps to find out which Instagram accounts don't follow you back
            </p>
          </div>

          <Tabs defaultValue="zip" className="w-full">
            <TabsList className="grid w-full grid-cols-2 mb-8">
              <TabsTrigger value="zip">Using ZIP Upload</TabsTrigger>
              <TabsTrigger value="individual">Using Individual Files</TabsTrigger>
            </TabsList>
            
            <TabsContent value="zip" className="space-y-8">
              <Step
                number={1}
                title="Request Your Instagram Data"
                description="Go to your Instagram account settings and request to download your data in JSON format."
                icon={<Download className="h-8 w-8 text-purple-500" />}
                imageUrl="/placeholder.svg"
              />
              
              <Step
                number={2}
                title="Locate the ZIP File"
                description="Once you receive the data from Instagram, download and unzip it. You'll need the entire ZIP file that Instagram sent you."
                icon={<FileJson className="h-8 w-8 text-purple-500" />}
                imageUrl="/placeholder.svg"
              />
              
              <Step
                number={3}
                title="Upload the ZIP File"
                description="Click on the 'Upload ZIP' button and select your Instagram data ZIP file."
                icon={<Upload className="h-8 w-8 text-purple-500" />}
                imageUrl="/placeholder.svg"
              />
              
              <Step
                number={4}
                title="View Your Results"
                description="The tool will automatically extract and analyze your followers and following data to show you who doesn't follow you back."
                icon={<Search className="h-8 w-8 text-purple-500" />}
                imageUrl="/placeholder.svg"
              />
            </TabsContent>
            
            <TabsContent value="individual" className="space-y-8">
              <Step
                number={1}
                title="Request Your Instagram Data"
                description="Go to your Instagram account settings and request to download your data in JSON format."
                icon={<Download className="h-8 w-8 text-purple-500" />}
                imageUrl="/placeholder.svg"
              />
              
              <Step
                number={2}
                title="Locate the JSON Files"
                description="After unzipping the Instagram data package, find 'followers_1.json' and 'following.json' in the 'connections/followers_and_following/' folder."
                icon={<FileJson className="h-8 w-8 text-purple-500" />}
                imageUrl="/placeholder.svg"
              />
              
              <Step
                number={3}
                title="Upload Both Files"
                description="Click on the 'Upload Individual Files' button and select both your followers and following JSON files."
                icon={<Upload className="h-8 w-8 text-purple-500" />}
                imageUrl="/placeholder.svg"
              />
              
              <Step
                number={4}
                title="View Your Results"
                description="The tool will analyze your data and show you which accounts don't follow you back."
                icon={<Search className="h-8 w-8 text-purple-500" />}
                imageUrl="/placeholder.svg"
              />
            </TabsContent>
          </Tabs>

          <div className="mt-12 text-center">
            <Link 
              to="/" 
              className="px-6 py-3 bg-gradient-to-r from-instagram-purple via-instagram-pink to-instagram-blue text-white rounded-full font-medium hover:opacity-90 transition-opacity"
            >
              Get Started Now
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
};

// Step component for each instruction
const Step = ({ 
  number, 
  title, 
  description, 
  icon, 
  imageUrl 
}: { 
  number: number;
  title: string;
  description: string;
  icon: React.ReactNode;
  imageUrl: string;
}) => {
  return (
    <Card className="p-6">
      <div className="flex flex-col md:flex-row gap-6">
        <div className="flex-shrink-0 flex flex-col items-center">
          <div className="w-16 h-16 rounded-full bg-purple-100 flex items-center justify-center mb-3">
            {icon}
          </div>
          <div className="w-px h-8 bg-purple-200 hidden md:block" />
        </div>
        <div className="flex-1">
          <div className="flex items-center mb-2">
            <span className="mr-2 font-bold text-purple-600">STEP {number}</span>
            <h3 className="text-xl font-medium">{title}</h3>
          </div>
          <p className="text-gray-600 mb-4">{description}</p>
          <div className="border border-gray-200 rounded-lg overflow-hidden bg-gray-50">
            <div className="aspect-w-16 aspect-h-9">
              {/* This is where you can manually add images later */}
              <img 
                src={imageUrl} 
                alt={`Step ${number}: ${title}`} 
                className="w-full h-64 object-cover object-center"
              />
            </div>
          </div>
        </div>
      </div>
    </Card>
  );
};

export default HowItWorks;
