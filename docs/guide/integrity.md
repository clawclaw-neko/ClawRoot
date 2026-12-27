# Integrity and repair

Every container keeps a manifest of its files. ClawRoot uses it to detect missing
files, changed size/mode and broken executables, then restores them from the cached
image.

```bash
clawroot check debian
clawroot check debian --deep --pkg
clawroot repair debian
clawroot complete debian --download
```

- `check` compares the rootfs with the manifest, including dynamic loaders.
- `repair` restores missing or changed files from the image cache.
- `complete` fills every missing file; add `--download` to fetch the image when the
  cache is empty.

Configuration defaults:

```bash
clawroot config set integrity_check true
clawroot config set integrity_deep false
clawroot config set auto_repair false
```

On the Android app, the container's "More" sheet exposes the same operations. The
post-install hook also restores executable bits recorded in the manifest.
