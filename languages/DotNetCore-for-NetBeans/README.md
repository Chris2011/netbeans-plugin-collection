# .NET Core for NetBeans

C#, F# and VB.NET projects in Apache NetBeans. Work in progress.

![A C# file with an error](screenshots/editor.png)

## Projects

- *File › New Project › .NET* offers every project template of your .NET SDK, WPF, Windows Forms, ASP.NET and those you
  installed yourself. The plugin asks the .NET CLI for them when NetBeans starts.
- The wizard shows the options of the template, such as the framework, and creates a solution, a project, or a project in
  an existing solution.
- Solutions (`.sln`) from Visual Studio open as projects, with their dependencies and properties.
- Build, Rebuild, Clean, Run, Test, Restore Packages and Publish run through the .NET CLI: in the context menu of solutions
  and projects, the first five also in the menu *Run*. Errors in the Output window link to the source. *Run* on a solution
  asks for the project when there are several programs.
- *Dependencies*: the context menu adds NuGet packages (`Serilog` or `Serilog@4.0.0`) and project references and removes them.

![Choosing a template](screenshots/new-project.png)

## C# editor

Without any setup the plugin colors C# files, folds blocks, `#region`, comments and using directives, indents new lines and
comments lines out (*Toggle Comment*, Ctrl+Shift+C). The rest comes from the language server
[csharp-ls](https://github.com/razzmatazz/csharp-language-server) (MIT). When it is missing, a notification offers to install
it into your NetBeans user directory, in the version that fits your .NET SDK. A csharp-ls in the `PATH` works too.

- Code completion, documentation and parameters
- Go to Declaration (Ctrl+click), also into the other projects of the solution
- Find Usages and Rename
- Errors and warnings with fixes behind the light bulb (Alt+Enter), such as removing using directives
- *Source › Format*, colors by meaning, outline in the Navigator

Good to know:

- The server first loads the whole solution. Errors of a file that was already open then appear after its first change.
- Each project with an open C# file starts a server of its own, about 200 MB each.
- The *Visual* tab is still empty.
- Debugging and C++ projects (`.vcxproj`) are not supported, the .NET CLI cannot do either.

## Requirements

- Apache NetBeans 13 or newer
- [.NET SDK](https://dotnet.microsoft.com/download) 8 or newer for the language server. Another path than the one in the `PATH`:
  *Tools › Options › .NET Core CLI*

## Development

```
gradlew :DotNetCore-for-NetBeans:build    # unit tests and NBM
```

## License

The C# grammar is from [dotnet/csharp-tmLanguage](https://github.com/dotnet/csharp-tmLanguage) (MIT), the icons of the
templates are from [Tabler Icons](https://github.com/tabler/tabler-icons) (MIT).
