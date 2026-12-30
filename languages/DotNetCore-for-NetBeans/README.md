# .NET Core for NetBeans

C#, F# and VB.NET projects in Apache NetBeans. Work in progress.

![A C# file with an error](screenshots/editor.png)

## Projects

- *File › New Project › .NET* offers every project template of your .NET SDK, WPF, Windows Forms, ASP.NET and those you
  installed yourself. The plugin asks the .NET CLI for them when NetBeans starts.
- The wizard shows the options of the template, such as the framework, and creates a solution, a project, or a project in
  an existing solution. The .NET CLI creates all of them.
- .NET Framework 4.6.2 to 4.8.1: choose it as *framework* for console, library, WPF and Windows Forms projects in C#. They
  have the new project format.
- Projects in the old format of Visual Studio, also with `packages.config`: MSBuild builds, runs, cleans and publishes them, and
  a solution that has one. The plugin finds the MSBuild of Visual Studio or its Build Tools; another one goes into the options.
- Solutions (`.sln`) from Visual Studio open as projects, with their dependencies and properties.
- Build, Rebuild, Clean, Run, Debug, Test, Restore Packages and Publish run through the .NET CLI: in the context menu of solutions
  and projects, the first six also in the main menu. Errors in the Output window link to the source. *Run* and *Debug* on a
  solution ask for the project when there are several programs.
- *Dependencies*: the context menu adds NuGet packages (`Serilog` or `Serilog@4.0.0`) and project references and removes them.

![Choosing a template](screenshots/new-project.png)

## NuGet packages

*Manage NuGet Packages...* in the context menu of a solution, a project or *Dependencies* opens the package manager:

- *Browse* searches your package sources, *Installed* lists what the projects have, *Updates* what has a newer version.
- Choose the version, tick the projects, then *Install*, *Update* or *Uninstall*. *Update All* takes every newest version.
- Projects with `packages.config` are not in the list, the .NET CLI cannot change them.
- Sources and sign-in come from your `nuget.config`. Searching needs the .NET SDK 8.0.2 or newer.

![The NuGet package manager](screenshots/nuget.png)

## Debugging

Click into the margin of a C# file to set a breakpoint, then *Debug*. Variables, call stack, threads and stepping are in the
debugger windows of NetBeans.

The work is done by [netcoredbg](https://github.com/Samsung/netcoredbg) (MIT), which you install once. Choose one way:

- *Tools › Options › .NET Core*, *Install* next to *Debugger*: downloads it from GitHub (4 MB), checks it and puts it into your
  NetBeans user directory. The first *Debug* without a debugger offers the same in a notification.
- Your own build: put it on the `PATH` or set its path in the options.

Limits:

- Programs for .NET only, not for .NET Framework, and with the usual output folder `bin/Debug`.
- The program cannot read from the console while it is debugged.
- Environment and address of a web project come from `Properties/launchSettings.json`.

## Visual editor for XAML and Windows Forms

XAML files, forms (`Form1.cs`) and their `*.Designer.cs` have the tab *Visual* next to *Source*. To see both, split the editor
(the button on the right of its toolbar) and choose a tab on each side. The picture follows while you type. While the source is
wrong, the last picture stays and the line below says why.

![A window with its button moved to the top](screenshots/xaml.png)

- Click an element to select it, its place in the source is selected too. Drag it to move it, drag a handle to resize it. The
  arrow keys move by one pixel, with Shift by ten; Esc cancels. Undo works as in the source.
- XAML: in a `Canvas` its place changes, in a `Grid` the margin, and in panels such as `StackPanel` the order.
- Windows Forms: `Location` and `Size` in the `*.Designer.cs`. Docked controls and those in a flow or table layout stay where
  their container puts them.

![A form while its button moves](screenshots/forms.png)

- There is no palette and no property list yet: new elements, texts and colors go into the source.
- Only on Windows: a small program draws with WPF and Windows Forms. It is built with your .NET SDK at the first use.
- Nothing of your project runs for the picture. Controls of your own are boxes with their name; images and resources from
  `App.xaml` or `.resx` files are missing. Forms in Visual Basic have no *Visual* tab.

## C# editor

Without any setup the plugin colors C# files, folds blocks, `#region`, comments and using directives, indents new lines and
comments lines out (*Toggle Comment*, Ctrl+Shift+C). The rest comes from the language server
[csharp-ls](https://github.com/razzmatazz/csharp-language-server) (MIT). When it is missing, a notification offers to install
it into your NetBeans user directory, in the version that fits your .NET SDK. A csharp-ls in the `PATH` works too.

- Code completion, documentation and parameters
- Go to Declaration (Ctrl+click), also into the other projects of the solution
- Find Usages and Rename
- Errors and warnings with fixes behind the light bulb (Alt+Enter), such as removing using directives
- The same errors and warnings of all files of the solution in *Window › Action Items*
- Code nobody needs in gray: using directives, variables, fields, private methods, unreachable statements. The color is
  *Unused Element* in *Tools › Options › Fonts & Colors › C#*, with those for classes, methods, parameters and so on
- *Source › Format*, colors by meaning, outline in the Navigator

Good to know:

- The server first loads the whole solution, errors appear after that. It starts with the first C# file you open.
- Each project with an open C# file starts a server of its own, about 200 MB each.
- C++ projects (`.vcxproj`) are not supported, only MSBuild builds them as a part of a solution.

## Notebooks

*File › New File › C# › C# Notebook*, or open an `.ipynb` file. The tab *Notebook* shows its cells, *Source* the JSON.

![A C# notebook](screenshots/notebook.png)

- It looks and works as in Jupyter: Shift+Enter runs a cell and goes on, Ctrl+Enter stays, Alt+Enter adds a cell below.
- Escape leaves the editor of a cell, Enter goes back. Outside of it single keys work: A and B add a cell above and below,
  X, C and V cut, copy and paste, M, Y and R make it Markdown, code or raw text, Up and Down select another one.
- Markdown is shown formatted, a double click edits it. Pictures are only shown when they lie beside the notebook.
- The bar has *Stop*, *Restart* and *Restart and run all*, which stops at the first error. The circle at the right is full
  while cells run.
- All cells share one session: variables, methods, types and `using` lines stay until *Restart* or *Stop*. The value of a last line without
  semicolon is shown, `Display(value)` shows one in between.
- `#r "nuget: Humanizer, 2.14.1"` loads a package, `#r "lib/My.dll"` a library. Paths start at the folder of the notebook.
- Opening a notebook runs nothing. Cells run with your rights, so read a notebook of somebody else first.
- The files work in Jupyter and VS Code too. Notebooks in other languages can be read and edited, but not run.
- No Jupyter and no Polyglot Notebooks needed, which Microsoft ended in 2026: a small program that is built with your .NET SDK
  runs the cells.
- Not yet: code completion in cells, formulas, tables and charts as output. More of what may come is in [LATER.md](LATER.md).

## Requirements

- Apache NetBeans 25 or newer
- [.NET SDK](https://dotnet.microsoft.com/download) 8 or newer for the language server. Another path than the one in the `PATH`:
  *Tools › Options › .NET Core*

## Development

```
gradlew :DotNetCore-for-NetBeans:build    # unit tests and NBM
```

## License

The C# grammar is from [dotnet/csharp-tmLanguage](https://github.com/dotnet/csharp-tmLanguage) (MIT), the icons of the
templates are from [Tabler Icons](https://github.com/tabler/tabler-icons) (MIT).
