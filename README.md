# Instagram Mutual Detector (imud)

Find which Instagram accounts you follow that don’t follow you back, and which follow you that you don’t follow back. All processing is local in your browser.

Live: https://imud.vercel.app

## Features
- Upload Instagram export ZIP or individual JSON files
- Detect non-followers and non-following lists
- Switch view modes
- Fast, client-side only (no server upload)
- Simple, responsive UI

## How It Works
1. Download your Instagram data (Followers & Following, JSON format).
2. Upload ZIP (or the followers + following JSON files).
3. App parses, compares, and shows:
   - Non-followers = accounts you follow but they don’t follow you.
   - Non-following = accounts that follow you but you don’t follow them.
4. Reset to start over.

## Privacy
Your files never leave your device. No external API calls for your data.

## Tech Stack
React, Vite, TypeScript, Tailwind CSS, shadcn-ui/Radix, React Router, React Query (prepared), JSZip, lucide-react.

## Quick Start
```bash
git clone <REPO_URL>
cd imud
npm install
npm run dev
# visit http://localhost:8080
```

Build:
```bash
npm run build
npm run preview
```

## Basic Structure
- src/main.tsx: Entry
- src/App.tsx: Providers + routes
- src/pages/: Index, HowItWorks, NotFound
- src/components/: UI components
- src/utils/instagram: Parsing & diff logic
- tailwind.config.ts / components.json: Styling & shadcn setup

## Contributing
Keep imports using "@/..." aliases. Client-side only. Open an issue or discuss before large changes.

## License
Private (add a license if open-sourcing).

## Author
Created by @gilang.wib

Need me to commit this README.md to the repo? Say: Commit README.