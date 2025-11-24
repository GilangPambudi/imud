"use client"

import React, { useState } from 'react';
import { usePathname, useRouter } from 'next/navigation';
import { HelpCircle, Menu, X, ArrowLeft } from 'lucide-react';
import Link from 'next/link';
import { useIsMobile } from '@/hooks/use-mobile';
import { Button } from '@/components/ui/button';
import Image from 'next/image';

interface NavbarProps {
  uploadMode: 'zip' | 'individual';
  setUploadMode: (mode: 'zip' | 'individual') => void;
}

const Navbar: React.FC<NavbarProps> = ({ uploadMode, setUploadMode }) => {
  const isMobile = useIsMobile();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const pathname = usePathname();
  const router = useRouter();
  const isHowPage = pathname === '/how';

  const toggleMenu = () => {
    setMobileMenuOpen(!mobileMenuOpen);
  };

  const handleBackClick = () => {
    router.push('/');
  };

  return (
    <header className="w-full bg-white shadow-sm py-4 px-4 md:px-6 sticky top-0 z-10">
      <div className="container mx-auto px-2">
        <div className="flex justify-between items-center">
          <div className="flex items-center">
            <Image src="/logo.png" alt="Logo" width={32} height={32} className="mr-1 rounded-full" />
            <Link href="/" className="text-sm md:text-2xl font-bold gradient-text">Instagram Mutual Detector</Link>
          </div>

          {isMobile ? (
            <div className="flex items-center space-x-2">
              <Link
                href="/how"
                className={`flex items-center text-muted-foreground hover:text-primary transition-colors ${isHowPage ? 'hidden' : 'block'}`}
              >
                <HelpCircle className="h-4 w-4 mr-1" />
              </Link>

              {isHowPage ? (
                <button
                  onClick={handleBackClick}
                  className="p-2 text-muted-foreground cursor-pointer"
                  aria-label="Go back to home"
                >
                  <ArrowLeft size={20} />
                </button>
              ) : (
                <button
                  onClick={toggleMenu}
                  className="p-2 text-muted-foreground cursor-pointer"
                  aria-label={mobileMenuOpen ? "Close menu" : "Open menu"}
                >
                  {mobileMenuOpen ? <X size={20} /> : <Menu size={20} />}
                </button>
              )}
            </div>
          ) : (
            <div className="flex items-center">
              {isHowPage ? (
                <Button
                  onClick={handleBackClick}
                  className="flex items-center text-muted-foreground hover:text-primary transition-colors"
                  variant="outline"
                >
                  <ArrowLeft size={16} className="mr-1" />
                  <span>Back to Home</span>
                </Button>
              ) : (
                <>
                  <Link
                    href="/how"
                    className="mr-4 flex items-center text-muted-foreground hover:text-primary transition-colors"
                  >
                    <HelpCircle className="h-5 w-5 mr-1" />
                    <span>How It Works</span>
                  </Link>

                  <div className="flex border bg-secondary rounded-lg overflow-hidden">
                    <button
                      onClick={() => setUploadMode('zip')}
                      className={`px-4 py-1.5 text-sm ${uploadMode === 'zip'
                        ? 'bg-primary text-white'
                        : 'bg-transparent text-muted-foreground hover:bg-muted'
                        } transition-colors duration-200 cursor-pointer`}
                    >
                      Upload ZIP
                    </button>
                    <button
                      onClick={() => setUploadMode('individual')}
                      className={`px-4 py-1.5 text-sm ${uploadMode === 'individual'
                        ? 'bg-primary text-white'
                        : 'bg-transparent text-muted-foreground hover:bg-muted'
                        } transition-colors duration-200 cursor-pointer`}
                    >
                      Upload Individual Files
                    </button>
                  </div>
                </>
              )}
            </div>
          )}
        </div>

        {/* Mobile menu - only show if on index page */}
        {isMobile && mobileMenuOpen && !isHowPage && (
          <div className="mt-4 pb-2 border-t pt-2">
            <div className="flex flex-col space-y-3">
              <div className="flex flex-col space-y-2 border bg-secondary rounded-lg overflow-hidden p-1">
                <button
                  onClick={() => {
                    setUploadMode('zip');
                    setMobileMenuOpen(false);
                  }}
                  className={`px-4 py-2 text-sm rounded-md ${uploadMode === 'zip'
                    ? 'bg-primary text-white'
                    : 'bg-transparent text-muted-foreground'
                    } transition-colors duration-200 cursor-pointer`}
                >
                  Upload ZIP
                </button>
                <button
                  onClick={() => {
                    setUploadMode('individual');
                    setMobileMenuOpen(false);
                  }}
                  className={`px-4 py-2 text-sm rounded-md ${uploadMode === 'individual'
                    ? 'bg-primary text-white'
                    : 'bg-transparent text-muted-foreground'
                    } transition-colors duration-200 cursor-pointer`}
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
