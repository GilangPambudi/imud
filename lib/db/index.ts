import { drizzle, type MySql2Database } from "drizzle-orm/mysql2";
import mysql from "mysql2/promise";
import * as schema from "./schema";

type Db = MySql2Database<typeof schema>;

const globalDb = globalThis as typeof globalThis & { __imudDb?: Db };

export function db(): Db {
  const url = process.env.DATABASE_URL;
  if (!url) throw new Error("DATABASE_URL is not set");
  globalDb.__imudDb ??= drizzle(
    mysql.createPool({ uri: url, connectionLimit: 5, timezone: "Z" }),
    { schema, mode: "default" },
  );
  return globalDb.__imudDb;
}
