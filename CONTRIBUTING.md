# Contributing

Thanks for taking the time to help. Bug reports, translation fixes and small pull requests are all welcome.

## Reporting a bug

Open an issue and include:

- your Android version and phone model
- the app language and calendar (Jalali or Gregorian)
- what you did, what you expected, and what happened instead

Please don't attach backup files or screenshots that show private tasks.

## Translations

Strings live in:

- `app/src/main/res/values/strings.xml` (English)
- `app/src/main/res/values-fa/strings.xml` (Persian)
- `app/src/main/res/values-zh-rCN/strings.xml` (Simplified Chinese)

If you add a string, add it to all three files. A rough translation is fine; native speakers can polish it in review.

## Pull requests

1. Fork the repo and create a branch from `main`.
2. Keep the change focused on one thing.
3. Run the tests before pushing:

   ```sh
   ./gradlew :app:testDebugUnitTest
   ```

4. Describe what changed and how you tested it.

The app is offline by design. Changes that add network access, analytics or new permissions need a strong reason and will be discussed first.

## Security issues

Please don't open a public issue for security problems. Contact the maintainers privately through GitHub instead.
