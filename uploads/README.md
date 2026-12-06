# Drop wallpapers here

Put images inside a folder named after the category:

```
uploads/
  Nature/
    Sunset Hills.jpg
    Misty-Forest.png
  City/
    Mumbai Night.jpg
```

- Folder name → category (`Nature`), file name → title (`Sunset Hills`).
- JPG, PNG or WEBP, max 10 MB each.
- After you commit, the **Upload wallpapers** action uploads them to Cloudinary, adds them to
  Firestore (they appear in the app instantly) and then deletes them from this folder.
- Uploading a file with the same folder + name again replaces the old wallpaper.
