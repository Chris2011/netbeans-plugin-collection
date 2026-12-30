# .NET Core for NetBeans

C#, F# and VB.NET projects in Apache NetBeans. Work in progress.

![A C# file with an error](screenshots/editor.png)

## Projects

- *File › New Project › .NET* offers every project template of your .NET SDK, WPF, Windows Forms, ASP.NET and those you
  installed yourself. The plugin asks the .NET CLI for them when NetBeans starts.
- The wizard shows the options of the template, such as the framework, and creates a solution, a project, or a project in
  an existing solution.
- Solutions (`.sln`) from Visual Studio open as projects, with their dependencies and properties.

![Choosing a template](screenshots/new-project.png)

## C# editor

The plugin colors C# files without any setup. The rest comes from the language server
[csharp-ls](https://github.com/razzmatazz/csharp-language-server) (MIT). When it is missing, a notification offers to install
it into your NetBeans user directory, in the version that fits your .NET SDK. A csharp-ls in the `PATH` works too.

- Code completion, documentation and parameters
- Go to Declaration (Ctrl+click), also into the other projects of the solution
- Find Usages and Rename
- Errors and warnings, colors by meaning, outline in the Navigator

Good to know:

- The server first loads the whole solution. Errors of a file that was already open then appear after its first change.
- Each project with an open C# file starts a server of its own, about 200 MB each.
- The *Visual* tab is still empty.

## Requirements

- Apache NetBeans 13 or newer
- [.NET SDK](https://dotnet.microsoft.com/download) 8 or newer for the language server. Another path than the one in the `PATH`:
  *Tools › Options › .NET Core CLI*

## Development

```
gradlew :DotNetCore-for-NetBeans:build    # unit tests and NBM
```

## License

The C# grammar is from [dotnet/csharp-tmLanguage](https://github.com/dotnet/csharp-tmLanguage) (MIT).
