// WallHub bulk uploader
// Reads images from uploads/<Category>/<Title>.jpg, uploads each one to Cloudinary,
// creates the matching Firestore document in `wallpapers`, then deletes the local file.
//
// Env (GitHub secrets):
//   CLOUDINARY_URL            cloudinary://API_KEY:API_SECRET@CLOUD_NAME
//   FIREBASE_SERVICE_ACCOUNT  full JSON of a Firebase service-account key
//   WALLHUB_AUTHOR            optional author name stored on every wallpaper
import { appendFileSync, readdirSync, statSync, unlinkSync } from "node:fs";
import path from "node:path";
import { createHash } from "node:crypto";
import { v2 as cloudinary } from "cloudinary";
import { cert, initializeApp } from "firebase-admin/app";
import { getFirestore, Timestamp } from "firebase-admin/firestore";

const ROOT = path.resolve(process.argv[2] ?? "uploads");
const IMAGE_EXT = new Set([".jpg", ".jpeg", ".png", ".webp"]);
const MAX_BYTES = 10 * 1024 * 1024; // Cloudinary free plan per-image limit

function fail(message) {
  console.error(`\n❌ ${message}\n`);
  process.exit(1);
}

// ---- configuration -------------------------------------------------------
const rawCloudinary = (process.env.CLOUDINARY_URL ?? "").trim().replace(/^CLOUDINARY_URL=/, "");
if (!rawCloudinary) fail("Secret CLOUDINARY_URL is missing. Add it in GitHub → Settings → Secrets and variables → Actions.");
if (rawCloudinary.includes("<")) fail("CLOUDINARY_URL still contains a placeholder like <your_api_secret>. Paste your real API secret into it.");
let cloud;
try {
  cloud = new URL(rawCloudinary);
} catch {
  fail("CLOUDINARY_URL is not valid. It must look like cloudinary://123456:abcDEF@my-cloud");
}
cloudinary.config({
  cloud_name: cloud.hostname,
  api_key: decodeURIComponent(cloud.username),
  api_secret: decodeURIComponent(cloud.password),
  secure: true,
});

if (!process.env.FIREBASE_SERVICE_ACCOUNT) fail("Secret FIREBASE_SERVICE_ACCOUNT is missing.");
let serviceAccount;
try {
  serviceAccount = JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT);
} catch {
  fail("FIREBASE_SERVICE_ACCOUNT is not valid JSON. Paste the whole downloaded key file, from { to }.");
}
initializeApp({ credential: cert(serviceAccount) });
const db = getFirestore();
const author = process.env.WALLHUB_AUTHOR ?? "";

// ---- helpers -------------------------------------------------------------
const titleCase = (s) =>
  s.replace(/[_-]+/g, " ").replace(/\s+/g, " ").trim().toLowerCase().replace(/\b\p{L}/gu, (c) => c.toUpperCase());

// Non-Latin names (e.g. Hindi) get a short stable hash so they never collide.
const slug = (s) =>
  s.toLowerCase().normalize("NFKD").replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "") ||
  "wp-" + createHash("sha1").update(s).digest("hex").slice(0, 8);

function walk(dir) {
  let out = [];
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) out = out.concat(walk(full));
    else if (IMAGE_EXT.has(path.extname(entry.name).toLowerCase())) out.push(full);
  }
  return out;
}

// ---- main ----------------------------------------------------------------
let files = [];
try {
  files = walk(ROOT);
} catch {
  console.log(`No ${ROOT} folder — nothing to upload.`);
  process.exit(0);
}
if (files.length === 0) {
  console.log("No images found in uploads/. Put them in uploads/<Category>/ and push again.");
  process.exit(0);
}

console.log(`Found ${files.length} image(s).\n`);
const rows = [];
let ok = 0;
let failed = 0;

for (const file of files) {
  const relative = path.relative(ROOT, file);
  const parts = relative.split(path.sep);
  const category = parts.length > 1 ? titleCase(parts[0]) : "Other";
  const baseName = path.basename(file, path.extname(file));
  const title = titleCase(baseName);
  const id = `${slug(category)}-${slug(baseName)}`;
  const tags = [...new Set([category.toLowerCase(), ...title.toLowerCase().split(" ").filter((w) => w.length > 2)])];

  try {
    const size = statSync(file).size;
    if (size > MAX_BYTES) throw new Error(`file is ${(size / 1048576).toFixed(1)} MB; the limit is 10 MB`);

    const res = await cloudinary.uploader.upload(file, {
      folder: "wallhub",
      public_id: id,
      overwrite: true,
      resource_type: "image",
    });
    const imageUrl = res.secure_url;
    const thumbUrl = imageUrl.replace("/upload/", "/upload/w_600,q_auto/");

    await db.collection("wallpapers").doc(id).set({
      title,
      category,
      imageUrl,
      thumbUrl,
      width: res.width,
      height: res.height,
      tags,
      author,
      createdAt: Timestamp.now(),
    });

    unlinkSync(file); // keep the repo small; the image now lives on Cloudinary
    ok++;
    console.log(`✅ ${relative}  →  ${title} (${category}, ${res.width}×${res.height})`);
    rows.push(`| ✅ | ${relative} | ${title} | ${category} | ${res.width}×${res.height} |`);
  } catch (err) {
    failed++;
    const message = err?.message ?? err?.error?.message ?? String(err);
    console.error(`❌ ${relative}: ${message}`);
    rows.push(`| ❌ | ${relative} | ${message.replace(/\|/g, "/")} | | |`);
  }
}

const summary = `### WallHub upload\n\n**${ok} uploaded, ${failed} failed**\n\n| | File | Title / error | Category | Size |\n|---|---|---|---|---|\n${rows.join("\n")}\n`;
console.log(`\nDone: ${ok} uploaded, ${failed} failed.`);
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, summary);
if (failed > 0) process.exit(1);
