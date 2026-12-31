# Old Phone Auto

Fork of andreknieriem/open-headunit (imported at 3b9ffc71fbd4). Android Auto receiver for an old phone.

- Application id `com.jayparmar.oldphoneauto`; code package stays `com.andrerinas.openheadunit` so upstream fixes merge easily.
- Build the `github` flavor: `./gradlew :app:assembleGithubDebug`. minSdk 16, so guard newer APIs.
- In-app updates: `utils/AppUpdater.kt` (download, install), `utils/UpdateChecker.kt` (GitHub releases API). The repo must be public for them to work.
- A push to `main` that touches more than Markdown publishes a release every installed app is offered. Push only working code.
- Version is `1.0.<workflow run number>`. Never rename or recreate `release.yml`: its run number would restart at 1 and phones would ignore the updates.
- Signing key: repository secret `SIGNING_KEY`. Never commit or replace it.
- AGPL-3.0: keep LICENSE, upstream credits and the copyright line in About.
- Look: road signs. Flat asphalt background, one sign panel with an inset white line, Overpass type. Green = wireless, blue = USB, brown = Self Mode, yellow = warnings. Colors in `res/values*/colors.xml`, drawing in `utils/HomeUiHelper.kt`. No gradients or glows.
