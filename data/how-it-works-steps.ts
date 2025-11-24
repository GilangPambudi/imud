import {
  Settings,
  User,
  Info,
  Download,
  FileJson,
  Calendar,
  Key,
  Check,
  LucideIcon
} from 'lucide-react';

export interface StepData {
  number: number;
  title: string;
  description: string;
  icon: LucideIcon;
  imageUrl: string;
}

export const STEPS_DATA: StepData[] = [                 
  {
    number: 1,
    title: "Open Instagram Settings",
    description: "Open Instagram, tap the hamburger menu in the top right",
    icon: Settings,
    imageUrl: "/how/hamburger.webp"
  },
  {
    number: 2,
    title: "Go to Accounts Centre",
    description: "Click on 'Accounts Centre' under your account settings",
    icon: Info,
    imageUrl: "/how/account-centre.webp"
  },
  {
    number: 3,
    title: "Navigate to Your Information",
    description: "Scroll down and click on 'Your Information and Permissions'",
    icon: User,
    imageUrl: "/how/your-info.webp"
  },
  {
    number: 4,
    title: "Select Export",
    description: "Choose the export option from the menu",
    icon: Download,
    imageUrl: "/how/select-export.webp"
  },
  {
    number: 5,
    title: "Export Your Info",
    description: "Click on 'Export your info' to proceed",
    icon: FileJson,
    imageUrl: "/how/export-your-info.webp"
  },
  {
    number: 6,
    title: "Choose Profile",
    description: "Select the Instagram profile you want to export data from",
    icon: User,
    imageUrl: "/how/choose-profile.webp"
  },
  {
    number: 7,
    title: "Choose Where",
    description: "Select export to device.",
    icon: Download,
    imageUrl: "/how/choose-where.webp"
  },
  {
    number: 8,
    title: "Customise Information",
    description: "Select customise information.",
    icon: Check,
    imageUrl: "/how/customise.webp"
  },
  {
    number: 9,
    title: "Select Only Following and Followers",
    description: "Choose to export only 'Following' and 'Followers' data",
    icon: User,
    imageUrl: "/how/select-only-following-followers.webp"
  },
  {
    number: 10,
    title: "Select Custom Range and Format",
    description: "Set date range to 'All time' and format to 'JSON'",
    icon: Calendar,
    imageUrl: "/how/select-custom-range-and-format.webp"
  },
  {
    number: 11,
    title: "Input Password and Wait",
    description: "Enter your password to confirm and wait for the download to be ready. You'll receive an email notification.",
    icon: Key,
    imageUrl: "/how/input-password-and-wait.webp"
  }
];
