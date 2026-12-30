using System;
using System.Collections;
using System.Linq;
using System.Text.Json;

/// <summary>For the cells: <c>Display(value)</c> shows a value in the middle of a cell.</summary>
public static class Notebook
{
    const int Most = 100;
    static readonly JsonSerializerOptions Indented = new() { WriteIndented = true, IncludeFields = true };

    public static void Display(object? value) => Console.WriteLine(value == null ? "null" : Format(value));

    internal static string Format(object value)
    {
        if (value is string text)
        {
            return text;
        }
        if (value is IEnumerable items)
        {
            var found = items.Cast<object?>().Take(Most + 1).ToList();
            var lines = found.Take(Most).Select(i => i == null ? "null" : Format(i)).ToList();
            var all = lines.Sum(l => l.Length) < 80 && !lines.Any(l => l.Contains('\n'))
                ? "[" + string.Join(", ", lines) + "]" : string.Join("\n", lines);
            return found.Count > Most ? all + "\n... only the first " + Most : all;
        }
        var type = value.GetType();
        if (type.GetMethod("ToString", Type.EmptyTypes)?.DeclaringType != typeof(object))
        {
            return value.ToString() ?? "";
        }
        try
        {
            return type.Name + " " + JsonSerializer.Serialize(value, type, Indented).ReplaceLineEndings("\n");
        }
        catch (Exception) // properties that throw or point to each other
        {
            return value.ToString() ?? "";
        }
    }
}
