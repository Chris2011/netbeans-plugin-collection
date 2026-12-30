using System;
using System.Buffers.Binary;
using System.Collections.Generic;
using System.IO;
using System.Text.Json;

/// <summary>A change of the source: <c>Length</c> characters at <c>Start</c> become <c>Text</c>.</summary>
record Edit(int Start, int Length, string Text);

/// <summary>An element in the picture. <c>Start</c> is its place in the source.</summary>
record Box(int Id, string Name, int Start, double X, double Y, double Width, double Height);

/// <summary>What the mouse did with an element, in pixels.</summary>
record Change(int Id, double X, double Y, double Width, double Height);

/// <summary>Draws one kind of source and turns what the mouse does into changes of the source.</summary>
interface IDesigner
{
    (byte[] Png, List<Box> Boxes) Draw(string text);

    /// <summary>Changes of the text that was drawn last. Empty when the container places the element.</summary>
    List<Edit> Apply(Change change);
}

/// <summary>
/// Works for the "Visual" tab of the editor. Every message is a length (4 bytes, big endian) and JSON in UTF-8.
/// Requests are { "text": ... } to draw or { "change": { "Id": ... } }; answers have picture and boxes, edits, or error.
/// The argument says what the texts are: xaml or forms.
/// </summary>
static class Program
{
    [STAThread]
    static void Main(string[] arguments)
    {
        System.Windows.Forms.Application.SetHighDpiMode(System.Windows.Forms.HighDpiMode.DpiUnaware); // one unit is one pixel
        IDesigner designer = arguments[0] == "xaml" ? Xaml() : new FormsDesigner();
        using var input = Console.OpenStandardInput();
        using var output = Console.OpenStandardOutput();
        var length = new byte[4];
        while (input.ReadAtLeast(length, 4, false) == 4)
        {
            var message = new byte[BinaryPrimitives.ReadInt32BigEndian(length)];
            input.ReadExactly(message);
            var answer = JsonSerializer.SerializeToUtf8Bytes(Answer(designer, message));
            BinaryPrimitives.WriteInt32BigEndian(length, answer.Length);
            output.Write(length);
            output.Write(answer);
            output.Flush();
        }
    }

    /// <summary>Of its own: WPF must not load before the line about DPI ran.</summary>
    static IDesigner Xaml() => new XamlDesigner();

    static object Answer(IDesigner designer, byte[] message)
    {
        try
        {
            using var request = JsonDocument.Parse(message);
            if (request.RootElement.TryGetProperty("change", out var change))
            {
                return new { edits = designer.Apply(change.Deserialize<Change>()!) };
            }
            var (png, boxes) = designer.Draw(request.RootElement.GetProperty("text").GetString()!);
            return new { picture = png, boxes };
        }
        catch (Exception ex)
        {
            return new { error = ex.Message };
        }
    }
}
