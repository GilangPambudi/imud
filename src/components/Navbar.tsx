
import React from 'react';
import { Users, HelpCircle } from 'lucide-react';
import { Link } from 'react-router-dom';

interface NavbarProps {
  uploadMode: 'zip' | 'individual';
  setUploadMode: (mode: 'zip' | 'individual') => void;
}

const Navbar: React.FC<NavbarProps> = ({ uploadMode, setUploadMode }) => {
  return (
    <header className="w-full bg-white shadow-sm py-4 px-6 mb-8 sticky top-0 z-10">
      <div className="container mx-auto flex flex-col sm:flex-row justify-between items-center">
        <div className="flex items-center mb-4 sm:mb-0">
          <img
            src="/lovable-uploads/logo.png"
            alt="Logo"
            className="h-6 w-6 mr-2"
          />
          <h1 className="text-2xl font-bold gradient-text">Instagram Mutual Detector</h1>
        </div>

        <div className="flex items-center">
          <Link
            to="/how"
            className="mr-4 flex items-center text-gray-600 hover:text-purple-500 transition-colors"
          >
            <HelpCircle className="h-5 w-5 mr-1" />
            <span>How It Works</span>
          </Link>

          <div className="flex border bg-secondary rounded-lg overflow-hidden">
            <button
              onClick={() => setUploadMode('zip')}
              className={`px-4 py-2 text-sm ${uploadMode === 'zip'
                  ? 'bg-primary text-white'
                  : 'bg-transparent text-gray-600 hover:bg-gray-100'
                } transition-colors duration-200`}
            >
              Upload ZIP
            </button>
            <button
              onClick={() => setUploadMode('individual')}
              className={`px-4 py-2 text-sm ${uploadMode === 'individual'
                  ? 'bg-primary text-white'
                  : 'bg-transparent text-gray-600 hover:bg-gray-100'
                } transition-colors duration-200`}
            >
              Upload Individual Files
            </button>
          </div>
        </div>
      </div>
    </header>
  );
};

export default Navbar;
