
import React from 'react';
import { Card } from '@/components/ui/card';
import Navbar from '@/components/Navbar'; // Tambahkan impor Navbar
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
      <Navbar uploadMode="zip" setUploadMode={() => {}} /> {/* Tambahkan Navbar */}
      <div className="container mx-auto px-4 py-8 md:py-12">
        <div className="max-w-4xl mx-auto">
          <div className="text-center mb-8 md:mb-10">
            <h1 className="text-2xl md:text-3xl font-bold gradient-text mb-3 md:mb-4">How to Download Your Instagram Data</h1>
            <p className="text-gray-600 max-w-2xl mx-auto text-sm md:text-base">
              Follow these step-by-step instructions to export your Instagram followers and following data
            </p>
          </div>

          <div className="space-y-6 md:space-y-8">
            <Step
              number={1}
              title="Open Instagram Settings"
              description="Open Instagram, tap the hamburger menu in the top right"
              icon={<Settings className="h-6 w-6 md:h-8 md:w-8 text-purple-500" />}
              imageUrl="/lovable-uploads/9247f09e-2d8b-49f5-b279-7eb7e15b3184.png"
            />
            
            <Step
              number={2}
              title="Go to Accounts Centre"
              description="Click on 'Accounts Centre' under your account settings"
              icon={<Info className="h-6 w-6 md:h-8 md:w-8 text-purple-500" />}
              imageUrl="/lovable-uploads/dfd203ed-d8a6-4af6-ad0d-85708ff5bcdb.png"
            />
            
            <Step
              number={3}
              title="Navigate to Your Information"
              description="Scroll down and click on 'Your Information and Permissions'"
              icon={<User className="h-6 w-6 md:h-8 md:w-8 text-purple-500" />}
              imageUrl="/lovable-uploads/783712a2-fddb-4b00-b3b8-54449370113f.png"
            />
            
            <Step
              number={4}
              title="Download Your Information"
              description="Click on 'Download your information'"
              icon={<Download className="h-6 w-6 md:h-8 md:w-8 text-purple-500" />}
              imageUrl="/lovable-uploads/f77afa2a-2172-4340-8cf6-4bab1fc46034.png"
            />
            
            <Step
              number={5}
              title="Transfer Information"
              description="Click on 'Download or transfer information'"
              icon={<FileJson className="h-6 w-6 md:h-8 md:w-8 text-purple-500" />}
              imageUrl="/lovable-uploads/48dfb682-1ee5-4716-942f-eb9366265cf1.png"
            />
            
            <Step
              number={6}
              title="Select Information"
              description="Click 'Some of your information' to customize your download"
              icon={<Check className="h-6 w-6 md:h-8 md:w-8 text-purple-500" />}
              imageUrl="/lovable-uploads/fceb6b79-efbd-46bf-ac09-953d6e478620.png"
            />
            
            <Step
              number={7}
              title="Select Followers and Following"
              description="Scroll down, select 'Followers and Following', then click 'Next'"
              icon={<User className="h-6 w-6 md:h-8 md:w-8 text-purple-500" />}
              imageUrl="/lovable-uploads/f77afa2a-2172-4340-8cf6-4bab1fc46034.png"
            />
            
            <Step
              number={8}
              title="Download to Device"
              description="Choose 'Download to device' as your transfer method"
              icon={<Download className="h-6 w-6 md:h-8 md:w-8 text-purple-500" />}
              imageUrl="/lovable-uploads/b01525b8-f30d-43a4-84fb-b850d2db9999.png"
            />
            
            <Step
              number={9}
              title="Configure Download Settings"
              description="Set date range to 'All time' and format to 'JSON'"
              icon={<Calendar className="h-6 w-6 md:h-8 md:w-8 text-purple-500" />}
              imageUrl="/lovable-uploads/2b054716-f5d8-423d-a89b-d8fde7545738.png"
            />
            
            <Step
              number={10}
              title="Wait for Download"
              description="Wait for the Download button, you will get notification from email when the file is ready."
              icon={<Key className="h-6 w-6 md:h-8 md:w-8 text-purple-500" />}
              imageUrl="/lovable-uploads/48dfb682-1ee5-4716-942f-eb9366265cf1.png"
            />
          </div>

          <div className="mt-8 md:mt-12 text-center">
            <Link 
              to="/" 
              className="px-4 py-2 md:px-6 md:py-3 bg-gradient-to-r from-instagram-purple via-instagram-pink to-instagram-blue text-white rounded-full font-medium hover:opacity-90 transition-opacity text-sm md:text-base"
            >
              Start Analyzing
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
};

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
    <Card className="p-4 md:p-6">
      <div className="flex flex-col md:flex-row gap-4 md:gap-6">
        <div className="flex md:flex-col items-center md:items-center">
          <div className="w-12 h-12 md:w-16 md:h-16 rounded-full bg-purple-100 flex items-center justify-center mb-0 md:mb-3 mr-4 md:mr-0 flex-shrink-0">
            {icon}
          </div>
          <div className="hidden md:block w-px h-8 bg-purple-200" />
        </div>
        <div className="flex-1">
          <div className="flex flex-col md:flex-row md:items-center mb-2">
            <span className="text-sm md:text-base mr-0 md:mr-2 font-bold text-purple-600">STEP {number}</span>
            <h3 className="text-lg md:text-xl font-medium">{title}</h3>
          </div>
          <p className="text-sm md:text-base text-gray-600 mb-3 md:mb-4">{description}</p>
          <div className="border border-gray-200 rounded-lg overflow-hidden bg-gray-50">
            <img 
              src={imageUrl} 
              alt={`Step ${number}: ${title}`} 
              className="w-full object-contain mx-auto"
              style={{ maxHeight: "350px", height: "auto" }}
            />
          </div>
        </div>
      </div>
    </Card>
  );
};

export default HowItWorks;
