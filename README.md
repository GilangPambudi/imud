# imud

Tool pribadi buat cek siapa yang nggak follow balik di Instagram. Tiap snapshot menarik followers dan following langsung pakai session Instagram, menyimpannya ke MySQL, lalu menampilkan tiga daftar (nggak follback, fans, mutual) plus perubahan dibanding snapshot sebelumnya dari akun yang sama. Akses dikunci login Discord.

Mode lama (upload file ekspor Instagram) ada di branch `legacy-export`.

## Jalanin lokal

```bash
npm install
cp .env.example .env.local
npm run db:migrate
npm run dev
```

Isi `.env.local`:

| Variabel | Isi |
| --- | --- |
| `AUTH_SECRET` | `npx auth secret` atau `openssl rand -base64 32` |
| `AUTH_DISCORD_ID`, `AUTH_DISCORD_SECRET` | OAuth2 app di Discord Developer Portal, redirect `http://localhost:4300/api/auth/callback/discord` |
| `ALLOWED_DISCORD_IDS` | ID akun Discord yang boleh masuk, pisahkan dengan koma |
| `IG_COOKIES_FILE` | Path file `cookies.txt` (format Netscape) hasil ekspor dari browser yang login Instagram. Dibaca ulang tiap request |
| `CHROME_PATH` | Opsional. Kosong = pakai Google Chrome yang terpasang di sistem. Data ditarik lewat Chrome headless (Playwright) |
| `IG_SESSIONID` | Cadangan kalau `IG_COOKIES_FILE` kosong: cuma cookie `sessionid` |
| `DATABASE_URL` | MySQL, DB `imud` harus sudah dibuat sebelum `npm run db:migrate` |

## Catatan

- Akun yang dicek harus publik, atau di-follow akun pemilik session.
- Profil dibaca dari HTML halaman profil, karena endpoint profil Instagram (`web_profile_info`, `users/{id}/info`) ditolak atau kena 429 (Nov 2026). Followers/following lewat `api/v1/friendships`.
- Penarikan diberi jeda acak antar halaman. Kalau Instagram balas 429, tunggu dulu sebelum coba lagi.
- Request ke Instagram dari IP datacenter (VPS, serverless) gampang kena 429.
