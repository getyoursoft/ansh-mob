import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

// Produces a tiny, zero-JS, zero-React static placeholder directory strictly to satisfy
// Tauri's compile-time `frontendDist` requirement when building the native Kotlin/Compose
// Android APK (libjarvis_studio_gui_lib.so carries the Rust core + JNI bridge).
const scriptDir = path.dirname(fileURLToPath(import.meta.url));
const outDir = path.resolve(scriptDir, "..", "jarvis-studio-gui", "dist-android-native");
fs.mkdirSync(outDir, { recursive: true });
fs.writeFileSync(
  path.join(outDir, "index.html"),
  `<!doctype html><html lang="en"><head><meta charset="utf-8"><title>ANSH Native</title></head><body></body></html>\n`,
  "utf8",
);
console.log(`Prepared zero-React native Android dist placeholder at ${outDir}`);
