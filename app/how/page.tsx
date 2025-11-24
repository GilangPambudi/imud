"use client"

import React from 'react';
import { Card } from '@/components/ui/card';
import Navbar from '@/components/ui/navbar';
import { LucideIcon } from 'lucide-react';
import Link from 'next/link';
import Image from 'next/image';
import { STEPS_DATA } from '@/data/how-it-works-steps';

const HowItWorks = () => {
    return (
        <div className="min-h-screen bg-background">
            <Navbar uploadMode="zip" setUploadMode={() => { }} />

            <div className="container mx-auto px-4 py-8 md:py-12">
                <div className="max-w-4xl mx-auto">
                    <div className="text-center mb-8 md:mb-10">
                        <h1 className="text-2xl md:text-3xl font-bold gradient-text mb-3 md:mb-4">How to Download Your Instagram Data</h1>
                        <p className="text-muted-foreground max-w-2xl mx-auto text-sm md:text-base">
                            Follow these step-by-step instructions to export your Instagram followers and following data
                        </p>
                    </div>

                    <div className="space-y-6 md:space-y-8">
                        {STEPS_DATA.map((step) => (
                            <Step
                                key={step.number}
                                number={step.number}
                                title={step.title}
                                description={step.description}
                                icon={step.icon}
                                imageUrl={step.imageUrl}
                            />
                        ))}
                    </div>

                    <div className="mt-8 md:mt-12 text-center">
                        <Link
                            href="/"
                            className="inline-block px-4 py-2 md:px-6 md:py-3 bg-primary text-primary-foreground rounded-full font-medium hover:opacity-90 transition-opacity text-sm md:text-base"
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
    icon: Icon,
    imageUrl
}: {
    number: number;
    title: string;
    description: string;
    icon: LucideIcon;
    imageUrl: string;
}) => {
    return (
        <Card className="p-4 md:p-6">
            <div className="flex flex-row gap-4 md:gap-6">
                <div className="flex flex-col items-center">
                    <div className="w-12 h-12 md:w-16 md:h-16 rounded-full bg-accent flex items-center justify-center mb-0 md:mb-3 flex-shrink-0">
                        <Icon className="h-6 w-6 md:h-8 md:w-8 text-primary" />
                    </div>
                    <div className="hidden md:block w-px h-8 bg-border" />
                </div>
                <div className="flex-1">
                    <div className="flex flex-col md:flex-row md:items-center mb-2">
                        <span className="text-sm md:text-base mr-0 md:mr-2 font-bold text-primary">STEP {number}</span>
                        <h3 className="text-lg md:text-xl font-medium">{title}</h3>
                    </div>
                    <p className="text-sm md:text-base text-muted-foreground mb-3 md:mb-4">{description}</p>
                    <div className="border border-border rounded-lg overflow-hidden bg-muted relative w-full" style={{ maxHeight: "350px" }}>
                        <Image
                            src={imageUrl}
                            alt={`Step ${number}: ${title}`}
                            width={800}
                            height={350}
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
