
import React from 'react';
import { Card } from '@/components/ui/card';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { 
  Settings, 
  User, 
  Info, 
  Download, 
  FileJson, 
  Calendar, 
  Key, 
  Check 
} from 'lucide-react';
import { Link } from 'react-router-dom';

const HowItWorks = () => {
  return (
    <div className="min-h-screen bg-gray-50">
      <div className="container mx-auto px-4 py-12">
        <div className="max-w-4xl mx-auto">
          <div className="text-center mb-10">
            <h1 className="text-3xl font-bold gradient-text mb-4">How to Download Your Instagram Data</h1>
            <p className="text-gray-600 max-w-2xl mx-auto">
              Follow these step-by-step instructions to export your Instagram followers and following data
            </p>
          </div>

          <div className="space-y-8">
            <Step
              number={1}
              title="Open Instagram Settings"
              description="Open your Instagram app or website and go to Settings. Click on 'Accounts Centre'."
              icon={<Settings className="h-8 w-8 text-purple-500" />}
              imageUrl="/placeholder.svg"
            />
            
            <Step
              number={2}
              title="Navigate to Your Information"
              description="Scroll down in the Accounts Centre and click on 'Your Information and Permissions'."
              icon={<Info className="h-8 w-8 text-purple-500" />}
              imageUrl="/placeholder.svg"
            />
            
            <Step
              number={3}
              title="Download Your Information"
              description="Click on 'Download Your Information' option."
              icon={<Download className="h-8 w-8 text-purple-500" />}
              imageUrl="/placeholder.svg"
            />
            
            <Step
              number={4}
              title="Transfer Information"
              description="Click on 'Download or Transfer Information'."
              icon={<FileJson className="h-8 w-8 text-purple-500" />}
              imageUrl="/placeholder.svg"
            />
            
            <Step
              number={5}
              title="Select Information"
              description="Click 'Some of your information' to customize your download."
              icon={<User className="h-8 w-8 text-purple-500" />}
              imageUrl="/placeholder.svg"
            />
            
            <Step
              number={6}
              title="Select Followers and Following"
              description="Scroll down, select 'Followers' and 'Following', then click 'Next'."
              icon={<Check className="h-8 w-8 text-purple-500" />}
              imageUrl="/placeholder.svg"
            />
            
            <Step
              number={7}
              title="Download to Device"
              description="Choose 'Download to device' as your transfer method."
              icon={<Download className="h-8 w-8 text-purple-500" />}
              imageUrl="/placeholder.svg"
            />
            
            <Step
              number={8}
              title="Configure Download Settings"
              description="Change date range to 'All time' and format to 'JSON'."
              icon={<Calendar className="h-8 w-8 text-purple-500" />}
              imageUrl="/placeholder.svg"
            />
            
            <Step
              number={9}
              title="Authenticate and Download"
              description="Input your Instagram password to complete the download. Wait for the file to be prepared."
              icon={<Key className="h-8 w-8 text-purple-500" />}
              imageUrl="/placeholder.svg"
            />
          </div>

          <div className="mt-12 text-center">
            <Link 
              to="/" 
              className="px-6 py-3 bg-gradient-to-r from-instagram-purple via-instagram-pink to-instagram-blue text-white rounded-full font-medium hover:opacity-90 transition-opacity"
            >
              Start Analyzing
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

