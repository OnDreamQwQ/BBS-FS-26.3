# Preserved test sources (not compiled)

These were deleted from `src/test/` and `src/addonApiChecks/` when the tree was mirrored to the
26.3 port, because they no longer compile against the ported sources. They are kept here, out of
every Gradle sourceSet, because they are the only thing that says what the port is supposed to do:

| file | what it proved |
|---|---|
| `test/java/.../cubic/jem/CemPackCheck.java`, `CemTest.java` | CEM pack parsing and rig assembly |
| `test/java/.../data/migration/StableIdsMigrationTest.java` | stable id migration mapping |
| `test/java/.../forms/FormRenderRecoveryTest.java`, `MaterialVisibilityTest.java` | form render recovery / material visibility |
| `test/java/.../utils/keyframes/AnchorInterpolationTest.java` | anchor keyframe interpolation |
| `test/java/.../utils/pose/PoseVisibilityTest.java` | pose visibility rules |
| `addonApiChecks/java/.../api/AddonApiCheck.java` (+ `resources/fabric.mod.json`) | addon API public surface |

To bring one back: fix it against the current API, move it into `src/test/java/...` with the same
relative path, and re-add the test sourceSet wiring in `build.gradle`. Do not resurrect them as a
block - each one is a claim that has to be re-earned against 26.3.
