import React from 'react';
import { Card } from '@/components/ui/card';
import Navbar from '@/components/Navbar';
import { Link } from 'react-router-dom';
import { STEPS_DATA } from '@/data/stepsData';

const HowItWorks = () => {
  return (
    <div className="min-h-screen bg-gray-50">
      <Navbar uploadMode="zip" setUploadMode={() => { }} />

      <div className="container mx-auto px-4 py-8 md:py-12">
        <div className="max-w-4xl mx-auto">
          <div className="text-center mb-8 md:mb-10">
            <h1 className="text-2xl md:text-3xl font-bold gradient-text mb-3 md:mb-4">How to Download Your Instagram Data</h1>
            <p className="text-gray-600 max-w-2xl mx-auto text-sm md:text-base">
              Follow these step-by-step instructions to export your Instagram followers and following data
            </p>
          </div>

          <div className="space-y-6 md:space-y-8">
            {STEPS_DATA.map((step) => {
              const Icon = step.icon;
              return (
                <Step
                  key={step.number}
                  number={step.number}
                  title={step.title}
                  description={step.description}
                  icon={<Icon className="h-6 w-6 md:h-8 md:w-8 text-purple-500" />}
                  imageUrl={step.imageUrl}
                />
              );
            })}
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
