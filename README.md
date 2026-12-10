<div align="center">

<img src="public/logo.png" alt="IMUD logo" width="96">

# IMUD

**Instagram Mutual Detector: see who doesn't follow you back, straight from your own Instagram data export.**

[![Live](https://img.shields.io/badge/Live-imud.pambudi.dev-111827?style=flat-square)](https://imud.pambudi.dev)
![Next.js](https://img.shields.io/badge/Next.js-16-000000?style=flat-square&logo=nextdotjs&logoColor=white)
![React](https://img.shields.io/badge/React-19-20232A?style=flat-square&logo=react&logoColor=61DAFB)
![TypeScript](https://img.shields.io/badge/TypeScript-3178C6?style=flat-square&logo=typescript&logoColor=white)

[Open the app](https://imud.pambudi.dev) · [Features](#features) · [Get your data](#get-your-instagram-data) · [Run locally](#run-locally)

</div>

---

## Features

- **Not following you back**: accounts you follow that don't follow you.
- **You don't follow back**: accounts that follow you but you don't follow.
- **Two ways to upload**: the whole export ZIP, or the individual `followers_*.json` and `following.json` files.
- **Searchable results** with a link to each profile and the date of the follow.
- **Private by design**: files are read and compared in your browser. Nothing is uploaded, and IMUD never asks for your Instagram login.
- **Step-by-step guide** with screenshots at [imud.pambudi.dev/how](https://imud.pambudi.dev/how).

## Get your Instagram data

Instagram lets you download your own followers and following lists:

1. In Instagram, open the menu and go to **Accounts Centre** → **Your information and permissions** → **Export your information**.
2. Create an export for your profile and choose **Export to device**.
3. Under **Customise information**, select only **Followers and following**.
4. Set the date range to **All time** and the format to **JSON**.
5. Confirm with your password. Instagram emails you when the file is ready; download the ZIP.

<details>
<summary>Screenshots</summary>

| Customise | Followers and following | All time + JSON | Confirm |
| :---: | :---: | :---: | :---: |
| <img src="public/how/customise.webp" width="180"> | <img src="public/how/select-only-following-followers.webp" width="180"> | <img src="public/how/select-custom-range-and-format.webp" width="180"> | <img src="public/how/input-password-and-wait.webp" width="180"> |

</details>

Then open [imud.pambudi.dev](https://imud.pambudi.dev) and drop the ZIP in.

## How it works

- The ZIP is opened in the browser with JSZip, and the followers and following files are picked out of it.
- Each file is checked against Instagram's export format (`relationships_following` for following), then turned into a list of usernames, profile links and dates.
- Follower files are merged and de-duplicated, and the two lists are compared with a `Set` lookup to find the accounts on one side only.

## Run locally

```bash
npm install
npm run dev
```

Then open `http://localhost:3000`. No environment variables are needed.

## Tech stack

- Next.js 16 and React 19 with TypeScript
- Tailwind CSS, Radix UI primitives and Lucide icons
- JSZip for reading the export in the browser
- Sonner for notifications and next-themes for dark mode
