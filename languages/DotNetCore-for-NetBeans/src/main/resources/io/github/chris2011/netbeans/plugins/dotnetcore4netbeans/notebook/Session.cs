using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Runtime.Loader;
using System.Text;
using System.Threading.Tasks;
using Microsoft.CodeAnalysis;
using Microsoft.CodeAnalysis.CSharp;
using Microsoft.CodeAnalysis.CSharp.Syntax;
using Microsoft.CodeAnalysis.Emit;

/// <summary>The code of a cell does not compile; the message has the places.</summary>
sealed class CompileException(string message) : Exception(message);

/// <summary>Each cell is a script that sees the variables, methods and types of the ones that ran before.</summary>
sealed class Session
{
    static readonly CSharpParseOptions Script = new(LanguageVersion.Latest, kind: SourceCodeKind.Script);
    static readonly string[] Usings = ["System", "System.IO", "System.Text", "System.Collections", "System.Collections.Generic",
        "System.Linq", "System.Net.Http", "System.Threading", "System.Threading.Tasks", "Notebook"];

    readonly List<MetadataReference> references = ((string)AppContext.GetData("TRUSTED_PLATFORM_ASSEMBLIES")!)
        .Split(Path.PathSeparator).Where(f => !Path.GetFileName(f).StartsWith("Microsoft.CodeAnalysis"))
        .Select(f => (MetadataReference)MetadataReference.CreateFromFile(f)).ToList();
    readonly Dictionary<string, Assembly> cells = [];
    readonly Libraries libraries = new();
    CSharpCompilation? previous;
    object?[] states = new object?[16]; // the first is for the host, which has nothing to say
    int count;

    public Session()
    {
        AssemblyLoadContext.Default.Resolving += (context, name) =>
            cells.GetValueOrDefault(name.Name!) ?? (libraries.Find(name.Name + ".dll") is { } file ? context.LoadFromAssemblyPath(file) : null);
        AssemblyLoadContext.Default.ResolvingUnmanagedDll += (_, name) =>
            new[] { name, name + ".dll", "lib" + name + ".so", "lib" + name + ".dylib" }.Select(libraries.Find)
                .Where(f => f != null).Select(f => NativeLibrary.Load(f!)).FirstOrDefault();
    }

    /// <returns>The value of the last expression, when it has no semicolon.</returns>
    public async Task<object?> Run(string code)
    {
        var options = new CSharpCompilationOptions(OutputKind.DynamicallyLinkedLibrary, usings: Usings, allowUnsafe: true,
            nullableContextOptions: NullableContextOptions.Annotations, metadataReferenceResolver: libraries,
            assemblyIdentityComparer: DesktopAssemblyIdentityComparer.Default);
        var name = "Cell" + ++count;
        var tree = CSharpSyntaxTree.ParseText(code, Script, "cell", Encoding.UTF8);
        foreach (var directive in ((CompilationUnitSyntax)tree.GetRoot()).GetReferenceDirectives())
        {
            references.AddRange(libraries.Load(directive.File.ValueText));
        }
        var compilation = CSharpCompilation.CreateScriptCompilation(name, tree, references,
            options.WithScriptClassName("Submission" + count), previous, typeof(object));
        var errors = compilation.GetDiagnostics().Where(d => d.Severity == DiagnosticSeverity.Error).Select(Describe).ToList();
        if (errors.Count > 0)
        {
            throw new CompileException(string.Join('\n', errors));
        }
        if (((CompilationUnitSyntax)tree.GetRoot()).Members.Count == 0) // only usings, #r or comments: nothing to start
        {
            previous = compilation;
            return null;
        }
        using var stream = new MemoryStream();
        using var symbols = new MemoryStream(); // for the lines of an exception
        var result = compilation.Emit(stream, symbols, options: new EmitOptions(debugInformationFormat: DebugInformationFormat.PortablePdb));
        if (!result.Success)
        {
            throw new CompileException(string.Join('\n', result.Diagnostics.Select(Describe)));
        }
        stream.Position = symbols.Position = 0;
        var assembly = cells[name] = AssemblyLoadContext.Default.LoadFromStream(stream, symbols);
        if (states.Length < count + 2)
        {
            Array.Resize(ref states, states.Length * 2);
        }
        var start = assembly.GetType("Submission" + count)!.GetMethod("<Factory>", BindingFlags.Static | BindingFlags.Public | BindingFlags.NonPublic)!;
        var value = await (Task<object?>)start.Invoke(null, [states])!;
        previous = compilation;
        return value;
    }

    static string Describe(Diagnostic error)
    {
        var place = error.Location.GetLineSpan().StartLinePosition;
        return $"({place.Line + 1},{place.Character + 1}): {error.Id}: {error.GetMessage()}";
    }
}
