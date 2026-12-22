# Hosting the animation gallery on GitLab (free)

1. Make a free account at gitlab.com, then **New project > Create blank project**.
   Name it `chaossuper-animations`, set **Visibility: Public**, tick **Initialize with a README**, and create it.
2. Upload this folder's files into the project (the **+** button > **Upload file**, or the Web IDE):
   `.gitlab-ci.yml`, `gallery_import.py`, `index.json` and the `animations` folder.
3. **Settings > Access tokens > Add new token**: name `gallery`, role **Maintainer**, scopes **api** and
   **write_repository**. Create it and copy the token.
4. **Settings > CI/CD > Variables > Add variable**: key `GALLERY_TOKEN`, value the token, tick **Mask variable**.
   (Optional: `ANIMATIONS_MANUAL` = `true` if you want to approve uploads by adding an `approved` label.)
5. **Build > Pipeline schedules > New schedule**: every 15 minutes (`*/15 * * * *`) or hourly, target branch `main`.
6. In the game's config/chaossuper-client.json set `"galleryRepo": "gitlab:YOURNAME/chaossuper-animations"` and
   `"galleryBranch": "main"` (or tell Claude the name and it becomes the default for everyone).

That's it: Online in the Style menu reads from your project, and Upload opens a pre-filled GitLab issue that the
schedule picks up and adds.
