# Hosting the animation gallery on GitLab (free)

1. Sign up at gitlab.com (a username of its own keeps your GitHub name out of it). **New project > Create blank project**,
   name it `chaossuper-animations`, **Public**, create.
2. **+ > New file**, name it `.gitlab-ci.yml`, paste in this folder's `.gitlab-ci.yml`, commit. (That's the only file needed:
   it starts the gallery itself.)
3. **Settings > Access tokens > Add new token**: `gallery`, role **Maintainer**, scopes **api** + **write_repository**; copy it.
   **Settings > CI/CD > Variables > Add variable**: key `GALLERY_TOKEN`, value the token, **Mask** on, **Protect** off.
4. **Build > Pipeline schedules > New schedule**: `*/15 * * * *` on `main`; save, then press play once.
5. In the client config set `"galleryRepo": "gitlab:USERNAME/chaossuper-animations"` and `"galleryBranch": "main"`.
