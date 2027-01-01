# Tempest Slime V11 — compact GitHub upload

Extract the outer download only. It contains three files. You only need to upload two to your repository.

1. At the root of your GitHub repository, upload `tempest-v11-project.zip` as a single file. Do not extract it before uploading.
2. Open the repository's `.github/workflows/` directory. Replace `build.yml` with the included `build.yml`. If that folder does not exist, create the workflow at `.github/workflows/build.yml`.
3. Commit both changes to the same branch. Disable any unrelated outdated workflow that still tries to validate or build loose source files.
4. Open Actions → build → Run workflow. Select the branch you updated. GitHub will extract and validate V11 in an isolated temporary directory, compile it, and provide the mod JAR under the `mod` artifact if the build succeeds.

You may leave existing loose V10/V11 files in the repository. The new build uses only the contents of the uploaded project ZIP. To edit the mod locally, extract the inner project ZIP, make your changes, and zip its contents again (keep build.gradle at the ZIP root). Then upload the updated project ZIP.

The original V11 project is unchanged. All 546 files, including 3D models, textures, skill wheel and flight changes, are inside the inner archive. The outer UPLOAD.md is for your reference and does not need to be uploaded.
