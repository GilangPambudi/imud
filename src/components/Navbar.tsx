
import React, { useState } from 'react';
import { Users, HelpCircle, Menu, X } from 'lucide-react';
import { Link } from 'react-router-dom';
import { useIsMobile } from '@/hooks/use-mobile';

interface NavbarProps {
  uploadMode: 'zip' | 'individual';
  setUploadMode: (mode: 'zip' | 'individual') => void;
}

const Navbar: React.FC<NavbarProps> = ({ uploadMode, setUploadMode }) => {
  const isMobile = useIsMobile();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const toggleMenu = () => {
    setMobileMenuOpen(!mobileMenuOpen);
  };

  return (
    <header className="w-full bg-white shadow-sm py-3 px-4 md:px-6 mb-4 md:mb-8 sticky top-0 z-10">
      <div className="container mx-auto">
        <div className="flex justify-between items-center">
          <div className="flex items-center">
            <img
              src="/lovable-uploads/logo.png"
              alt="Logo"
              className="h-5 w-5 md:h-6 md:w-6 mr-2"
            />
            <h1 className="text-lg md:text-2xl font-bold gradient-text">Instagram Mutual Detector</h1>
          </div>

          {isMobile ? (
            <div className="flex items-center">
              <button 
                onClick={toggleMenu}
                className="p-2 text-gray-600"
                aria-label={mobileMenuOpen ? "Close menu" : "Open menu"}
              >
                {mobileMenuOpen ? <X size={20} /> : <Menu size={20} />}
              </button>
            </div>
          ) : (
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
                  className={`px-4 py-1.5 text-sm ${
                    uploadMode === 'zip'
                      ? 'bg-primary text-white'
                      : 'bg-transparent text-gray-600 hover:bg-gray-100'
                  } transition-colors duration-200`}
                >
                  Upload ZIP
                </button>
                <button
                  onClick={() => setUploadMode('individual')}
                  className={`px-4 py-1.5 text-sm ${
                    uploadMode === 'individual'
                      ? 'bg-primary text-white'
                      : 'bg-transparent text-gray-600 hover:bg-gray-100'
                  } transition-colors duration-200`}
                >
                  Upload Individual Files
                </button>
              </div>
            </div>
          )}
        </div>

        {/* Mobile menu */}
        {isMobile && mobileMenuOpen && (
          <div className="mt-4 pb-2 border-t pt-2">
            <div className="flex flex-col space-y-3">
              <Link
                to="/how"
                className="flex items-center text-gray-600 hover:text-purple-500 transition-colors py-2"
                onClick={() => setMobileMenuOpen(false)}
              >
                <HelpCircle className="h-5 w-5 mr-2" />
                <span>How It Works</span>
              </Link>
              
              <div className="flex flex-col space-y-2 border bg-secondary rounded-lg overflow-hidden p-1">
                <button
                  onClick={() => {
                    setUploadMode('zip');
                    setMobileMenuOpen(false);
                  }}
                  className={`px-4 py-2 text-sm rounded-md ${
                    uploadMode === 'zip'
                      ? 'bg-primary text-white'
                      : 'bg-transparent text-gray-600'
                  } transition-colors duration-200`}
                >
                  Upload ZIP
                </button>
                <button
                  onClick={() => {
                    setUploadMode('individual');
                    setMobileMenuOpen(false);
                  }}
                  className={`px-4 py-2 text-sm rounded-md ${
                    uploadMode === 'individual'
                      ? 'bg-primary text-white'
                      : 'bg-transparent text-gray-600'
                  } transition-colors duration-200`}
                >
                  Upload Individual Files
                </button>
              </div>
            </div>
          </div>
        )}
      </div>
    </header>
  );
};

export default Navbar;
