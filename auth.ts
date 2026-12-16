import NextAuth from "next-auth";
import Discord from "next-auth/providers/discord";

const allowed = new Set(
  (process.env.ALLOWED_DISCORD_IDS ?? "")
    .split(",")
    .map((id) => id.trim())
    .filter(Boolean),
);

export const { handlers, auth, signIn, signOut } = NextAuth({
  providers: [
    Discord({
      issuer: "https://discord.com",
      authorization: { params: { scope: "identify" } },
    }),
  ],
  session: { strategy: "jwt" },
  trustHost: true,
  pages: { error: "/" },
  callbacks: {
    signIn({ account }) {
      return account?.provider === "discord" && allowed.has(account.providerAccountId);
    },
    jwt({ token, account }) {
      if (account) token.discordId = account.providerAccountId;
      return token;
    },
    session({ session, token }) {
      session.user.id = String(token.discordId ?? "");
      return session;
    },
  },
});

export async function allowedUser() {
  const user = (await auth())?.user;
  return user?.id && allowed.has(user.id) ? user : null;
}
