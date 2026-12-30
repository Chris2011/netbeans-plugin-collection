using System;
using System.Collections.Generic;
using System.Collections.Immutable;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Runtime.InteropServices;
using System.Text.RegularExpressions;
using Microsoft.CodeAnalysis;

/// <summary>Finds what <c>#r</c> names: "nuget: Name, Version" or the path of a library.</summary>
sealed class Libraries : MetadataReferenceResolver
{
    static readonly Regex Package = new(@"^nuget:\s*([\w.-]+)\s*(?:,\s*([\w.*+-]+)\s*)?$", RegexOptions.IgnoreCase);
    readonly List<string> folders = [];
    readonly Dictionary<string, string> restored = [];

    /// <returns>All libraries of a package: the compiler takes only one for each #r, so the session adds them itself.</returns>
    public IEnumerable<MetadataReference> Load(string reference)
    {
        if (Package.Match(reference) is not { Success: true } package || restored.ContainsKey(reference))
        {
            return [];
        }
        var folder = Restore(package.Groups[1].Value, package.Groups[2].Success ? package.Groups[2].Value : "*");
        var libraries = Directory.GetFiles(folder, "*.dll").Where(IsManaged).ToList();
        if (libraries.Count == 0)
        {
            throw new CompileException("This package has no library: " + package.Groups[1].Value);
        }
        folders.Add(folder);
        restored[reference] = libraries[0];
        return libraries.Select(f => MetadataReference.CreateFromFile(f));
    }

    public override ImmutableArray<PortableExecutableReference> ResolveReference(string reference, string? baseFilePath, MetadataReferenceProperties properties)
    {
        var file = restored.GetValueOrDefault(reference) ?? Path.GetFullPath(reference);
        if (!File.Exists(file))
        {
            return [];
        }
        folders.Add(Path.GetDirectoryName(file)!);
        return [MetadataReference.CreateFromFile(file, properties)];
    }

    public string? Find(string file) => folders.Select(f => Path.Combine(f, file)).FirstOrDefault(File.Exists);

    static bool IsManaged(string file)
    {
        try
        {
            System.Reflection.AssemblyName.GetAssemblyName(file);
            return true;
        }
        catch (BadImageFormatException)
        {
            return false;
        }
    }

    /// <summary>A project that only has the package: the CLI knows the sources of NuGet and what the package needs itself.</summary>
    static string Restore(string name, string version)
    {
        var project = Path.Combine(AppContext.BaseDirectory, "packages", name + "-" + version.Replace('*', 'x'));
        var output = Path.Combine(project, "out");
        if (!File.Exists(Path.Combine(output, "done")))
        {
            Console.WriteLine($"Restoring {name} {(version == "*" ? "" : version)}...");
            Directory.CreateDirectory(project);
            File.WriteAllText(Path.Combine(project, "packages.csproj"), $"""
                <Project Sdk="Microsoft.NET.Sdk">
                  <PropertyGroup>
                    <TargetFramework>net{Environment.Version.Major}.0</TargetFramework>
                    <RuntimeIdentifier>{RuntimeInformation.RuntimeIdentifier}</RuntimeIdentifier>
                    <SelfContained>false</SelfContained>
                    <CopyLocalLockFileAssemblies>true</CopyLocalLockFileAssemblies>
                    <GenerateAssemblyInfo>false</GenerateAssemblyInfo>
                    <AssemblyName>notebook-packages</AssemblyName>
                  </PropertyGroup>
                  <ItemGroup><PackageReference Include="{name}" Version="{version}" /></ItemGroup>
                </Project>
                """);
            var start = new ProcessStartInfo(Kernel.Cli, ["build", Path.Combine(project, "packages.csproj"), "-o", output, "-v", "q", "-nologo"])
            {
                RedirectStandardOutput = true,
                RedirectStandardInput = true
            };
            using var build = Process.Start(start)!;
            build.StandardInput.Close();
            var text = build.StandardOutput.ReadToEnd();
            build.WaitForExit();
            if (build.ExitCode != 0)
            {
                throw new CompileException(string.Join('\n', text.Split('\n').Where(l => l.Contains("error")).Select(l => l.Trim()).Distinct()));
            }
            File.Delete(Path.Combine(output, "notebook-packages.dll"));
            File.WriteAllText(Path.Combine(output, "done"), "");
        }
        return output;
    }

    public override bool Equals(object? other) => ReferenceEquals(this, other);

    public override int GetHashCode() => System.Runtime.CompilerServices.RuntimeHelpers.GetHashCode(this);
}
