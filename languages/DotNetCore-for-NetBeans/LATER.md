# Later

What C# and .NET also have and this plugin does not do yet. The core comes first: projects, editor, build, debugger, NuGet,
visual editor, notebooks. Nothing here is promised.

## Gaps in the core

These come before the extras.

- **Visual editor**: palette, property list, adding and deleting elements, double click for an event handler, resources of
  `App.xaml`, images, forms in Visual Basic
- **Debugger**: console input, attaching to a running program, .NET Framework, conditions on breakpoints, tests
- **Tests**: results as a tree in the Test Results window, running a single one (xUnit, NUnit, MSTest)
- **Solutions**: the new format `.slnx`, adding and removing projects, solution folders
- **Projects**: properties in a dialog, `packages.config`, `Directory.Packages.props`, choosing the SDK (`global.json`)
- **Notebooks**: code completion, formulas in Markdown, tables and charts as output, stopping a cell without losing the variables, sources of a `nuget.config` next to it
- **C# without a project**: `dotnet run app.cs` (.NET 10) and `.csx` scripts
- **F# and Visual Basic**: language servers of their own; now they only build and run

## Web

- **Razor and Blazor**: editor for `.razor` and `.cshtml`
- **Hot Reload**: `dotnet watch`
- **ASP.NET Core**: launch profiles, user secrets, development certificate, scaffolding, `.http` files, OpenAPI clients
- **SignalR and gRPC**: `.proto` files with generated clients
- **Old web projects**: ASP.NET MVC 5, Web Forms and WCF with IIS Express

## Desktop, mobile and games

- **.NET MAUI**: workloads, emulators, Hot Reload
- **Avalonia, Uno Platform, WinUI 3**: a preview for their kinds of XAML
- **Unity and Godot**: opening their projects, debugging
- **Editors** for `.resx`, `.settings` and app manifests
- **Installers**: MSIX, ClickOnce, WiX

## Data

- **Entity Framework Core**: migrations and scaffolding from a database (`dotnet ef`)
- **SQL Server**: database projects (`.sqlproj`), LocalDB
- **ML.NET**: training models

## Cloud

- **.NET Aspire**: app host and dashboard
- **Containers**: `dotnet publish` to an image, Dockerfile, debugging inside
- **Azure Functions, AWS Lambda, Orleans, Dapr**

## Quality and speed

- **Analyzers**: rules in `.editorconfig` with an editor, `dotnet format` for the whole solution
- **Coverage**: colors in the editor
- **Diagnostics**: `dotnet-trace`, `dotnet-counters`, `dotnet-dump`, `dotnet-gcdump`
- **BenchmarkDotNet**: running and comparing
- **Decompiler**: Go to Declaration into libraries (ILSpy)
- **Source generators and T4**: showing what they generate

## Shipping

- **Publish profiles**, single file, trimming, Native AOT
- **Own NuGet packages**: `dotnet pack` and push, symbols
- **.NET tools**: manifest, install and update; workloads
- **C++/CLI and COM**
