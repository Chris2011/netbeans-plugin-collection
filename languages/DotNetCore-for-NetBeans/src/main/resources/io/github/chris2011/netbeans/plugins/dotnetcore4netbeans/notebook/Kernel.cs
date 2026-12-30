using System;
using System.Buffers.Binary;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Text;
using System.Text.Json;

/// <summary>
/// Runs the cells of a notebook, one after the other in one session. Every message is a length (4 bytes, big endian) and JSON
/// in UTF-8. A request is { "code": ... }. While it runs, { "output": ... } comes for what the code prints; the last answer
/// is { "result": text or null } or { "error": ... }. The argument is the .NET CLI.
/// </summary>
static class Kernel
{
    static readonly Stream Output = Console.OpenStandardOutput();

    internal static string Cli { get; private set; } = "dotnet";

    static void Main(string[] arguments)
    {
        Cli = arguments.FirstOrDefault(Cli);
        using var input = Console.OpenStandardInput();
        Console.SetOut(new Printer());
        Console.SetError(new Printer());
        Console.SetIn(TextReader.Null); // the real one has the messages
        var session = new Session();
        var length = new byte[4];
        while (input.ReadAtLeast(length, 4, false) == 4)
        {
            var message = new byte[BinaryPrimitives.ReadInt32BigEndian(length)];
            input.ReadExactly(message);
            using var request = JsonDocument.Parse(message);
            object answer;
            try
            {
                var value = session.Run(request.RootElement.GetProperty("code").GetString()!).GetAwaiter().GetResult();
                answer = new { result = value == null ? null : Notebook.Format(value) };
            }
            catch (CompileException ex)
            {
                answer = new { error = ex.Message };
            }
            catch (Exception ex)
            {
                var cause = ex is TargetInvocationException { InnerException: { } inner } ? inner : ex;
                answer = new { error = cause.GetType().FullName + ": " + cause.Message + "\n" + Cells(cause.StackTrace) };
            }
            Send(answer);
        }
    }

    /// <summary>Without the lines of this program.</summary>
    static string Cells(string? trace)
    {
        var lines = (trace ?? "").Split('\n');
        var end = Array.FindIndex(lines, l => l.Contains(" at Session.") || l.Contains("<Initialize>") || l.Contains("<<Initialize>>"));
        return string.Join('\n', end < 0 ? lines : lines[..end]).TrimEnd();
    }

    static void Send(object answer)
    {
        var bytes = JsonSerializer.SerializeToUtf8Bytes(answer);
        var length = new byte[4];
        BinaryPrimitives.WriteInt32BigEndian(length, bytes.Length);
        lock (Output)
        {
            Output.Write(length);
            Output.Write(bytes);
            Output.Flush();
        }
    }

    /// <summary>What the code prints goes out line by line, so that a long run shows where it is.</summary>
    sealed class Printer : TextWriter
    {
        public override Encoding Encoding => Encoding.UTF8;

        public override void Write(char value) => Write(value.ToString());

        public override void Write(char[] buffer, int index, int count) => Write(new string(buffer, index, count));

        public override void Write(string? value)
        {
            if (!string.IsNullOrEmpty(value))
            {
                Send(new { output = value });
            }
        }

        public override void WriteLine(string? value) => Write(value + "\n");
    }
}
