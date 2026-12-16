# two-cores

A development tool that starts a program limited to two physical cores, from outside it, so the
program never changes its own affinity. Windows only (it reads the processor layout with foreign
function calls).

- It picks two cores from the first processor group: the fastest class, skipping the first core when
  that class has three or more, and joins their logical processors into the affinity mask.
- It starts the program with `cmd /c start "" /b /wait /affinity <mask>`, so the limit holds from the
  first instruction, and passes the program's exit code back. A Java program also gets
  `-XX:ActiveProcessorCount` and the mask in `-Dphotopher.twoCores.mask`.

Use it through Gradle:

- `.\gradlew :app-standard:perfReport -PperfTarget=<folder>` runs the timing report limited this way.
- `.\gradlew :app-standard:runTwoCores` runs the app itself limited this way.
- `.\gradlew :tools:two-cores:startLimited -PtwoCoresProgram=<exe> [-PtwoCoresArgs="a b"]` starts any program.

## What the affinity mask is

The mask is a number with one bit per logical processor: a bit set to 1 means the program may run on that
processor. The launcher prints it in hex. For example `3C` is `111100` in binary, so logical processors 2, 3, 4
and 5 (two cores with two hardware threads each). A program started with that mask can never run anywhere else.

## How to check it by hand

1. Start the limited program (for example `.\gradlew :app-standard:runTwoCores`).
2. Open Task Manager and go to the **Details** tab.
3. Right-click the program's process (`java.exe`) and choose **Set affinity**.
4. Only the chosen logical processors are ticked. Cancel the dialog without changing anything.
