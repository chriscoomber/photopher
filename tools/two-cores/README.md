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
