# Static analysis

Detekt 2.0.0-alpha.6 (`dev.detekt`) and ktlint 1.8 through the ktlint Gradle plugin 14.2.0 run on the `:app` module:

    gradle :app:detekt :app:ktlintCheck

They are not part of `test`, so the build loop stays fast. Findings that existed when the tools were added are recorded in
`app/detekt-baseline.xml` (910) and `app/ktlint-baseline.xml` (8,230, mostly wrapping style). New code is held to the rules.
Regenerate with `:app:detektBaseline` and `:app:ktlintGenerateBaseline`; format with `:app:ktlintFormat`.

What Detekt flagged most: MaxLineLength 503, MagicNumber 128, ReturnCount 57, CyclomaticComplexMethod 49, SwallowedException 20.
The existing code was left as is on purpose: wide mechanical edits risk behavior changes and the hot paths are tuned.
