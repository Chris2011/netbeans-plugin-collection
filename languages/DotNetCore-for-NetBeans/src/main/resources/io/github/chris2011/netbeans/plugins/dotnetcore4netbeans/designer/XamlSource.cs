using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Xml;
using System.Xml.Linq;

/// <summary>Knows where the elements of the picture are in the source, and changes them there.</summary>
sealed class XamlSource
{
    /// <summary>One element: from &lt; to behind its end, and the place where another attribute goes.</summary>
    sealed record Item(string Name, int Start, int End, int AttributesEnd, Dictionary<string, (int Start, int End)> Values);

    readonly string text;
    readonly List<int> lines = new() { 0 };
    readonly Dictionary<XElement, int> ends = new();
    readonly List<Item> items = new();
    readonly Dictionary<int, FrameworkElement> drawn = new();

    /// <summary>Marks the elements of the document, before XamlFilter takes attributes away.</summary>
    public XamlSource(string text, XDocument document)
    {
        this.text = text;
        for (var i = text.IndexOf('\n'); i >= 0; i = text.IndexOf('\n', i + 1))
        {
            lines.Add(i + 1);
        }
        FindEnds(document);
        Mark(document.Root!);
    }

    int Offset(IXmlLineInfo info) => lines[info.LineNumber - 1] + info.LinePosition - 1;

    void FindEnds(XDocument document)
    {
        using var reader = XmlReader.Create(new StringReader(text));
        using var next = document.Descendants().GetEnumerator();
        var open = new Stack<XElement>();
        while (reader.Read())
        {
            if (reader.NodeType == XmlNodeType.Element)
            {
                next.MoveNext();
                open.Push(next.Current);
                if (reader.IsEmptyElement)
                {
                    ends[open.Peek()] = TagEnd(open.Pop()) + 1;
                }
            }
            else if (reader.NodeType == XmlNodeType.EndElement)
            {
                ends[open.Pop()] = text.IndexOf('>', Offset((IXmlLineInfo)reader)) + 1;
            }
        }
    }

    int TagEnd(XElement element) =>
        text.IndexOf('>', element.LastAttribute == null ? Offset(element) : Value(element.LastAttribute).End);

    /// <summary>The value of an attribute, without its quotes.</summary>
    (int Start, int End) Value(XAttribute attribute)
    {
        var quote = text.IndexOfAny(new[] { '"', '\'' }, Offset(attribute));
        return (quote + 1, text.IndexOf(text[quote], quote + 1));
    }

    void Mark(XElement element)
    {
        var name = element.Name.LocalName;
        if (name.EndsWith(".Resources") || name.EndsWith("Template") || name == "Style")
        {
            return; // many things in the picture, or none
        }
        if (XamlFilter.IsElement(element.Name))
        {
            var end = TagEnd(element);
            end = text[end - 1] == '/' ? end - 1 : end;
            while (char.IsWhiteSpace(text[end - 1]))
            {
                end--;
            }
            items.Add(new Item(name, Offset(element) - 1, ends[element], end, element.Attributes()
                .Where(a => a.Name.Namespace == XNamespace.None).ToDictionary(a => a.Name.LocalName, Value)));
            element.SetAttributeValue("Uid", items.Count - 1);
        }
        foreach (var child in element.Elements())
        {
            Mark(child);
        }
    }

    /// <summary>Where the elements are after drawing.</summary>
    public List<Box> Boxes(FrameworkElement picture)
    {
        var result = new List<Box>();
        Collect(picture, picture, result);
        return result.OrderBy(b => b.Id).ToList();
    }

    void Collect(DependencyObject current, FrameworkElement picture, List<Box> result)
    {
        if (current is UIElement { Visibility: not Visibility.Visible })
        {
            return;
        }
        if (current is FrameworkElement element && int.TryParse(element.Uid, out var id) && id < items.Count && drawn.TryAdd(id, element))
        {
            var area = element.TransformToAncestor(picture).TransformBounds(new Rect(element.RenderSize));
            result.Add(new Box(id, items[id].Name, items[id].Start, area.X, area.Y, area.Width, area.Height));
        }
        for (var i = 0; i < VisualTreeHelper.GetChildrenCount(current); i++)
        {
            Collect(VisualTreeHelper.GetChild(current, i), picture, result);
        }
    }

    public List<Edit> Apply(Change change)
    {
        var element = drawn[change.Id];
        double width = Math.Max(1, element.ActualWidth + change.Width), height = Math.Max(1, element.ActualHeight + change.Height);
        var resized = change.Width != 0 || change.Height != 0;
        var values = new Dictionary<string, string>();
        void Size(string name, double value, bool changed)
        {
            if (changed)
            {
                values[name] = Number(value);
            }
        }
        if (change.Id == 0)
        {
            Size("Width", width, change.Width != 0);
            Size("Height", height, change.Height != 0);
        }
        else if (element.Parent is Canvas)
        {
            Size("Width", width, change.Width != 0);
            Size("Height", height, change.Height != 0);
            OnCanvas(values, "Left", Canvas.GetLeft(element), "Right", Canvas.GetRight(element), change.X, change.Width);
            OnCanvas(values, "Top", Canvas.GetTop(element), "Bottom", Canvas.GetBottom(element), change.Y, change.Height);
        }
        else if (element.Parent is Panel and not Grid || element.Parent is ItemsControl)
        {
            if (!resized)
            {
                return Reorder(change.Id, element, change);
            }
            Size("Width", width, change.Width != 0);
            Size("Height", height, change.Height != 0);
            if (change.Width != 0 && element.HorizontalAlignment == HorizontalAlignment.Stretch)
            {
                values["HorizontalAlignment"] = "Left"; // else it moves to the middle
            }
            if (change.Height != 0 && element.VerticalAlignment == VerticalAlignment.Stretch)
            {
                values["VerticalAlignment"] = "Top";
            }
        }
        else
        {
            var margin = element.Margin;
            var stretched = new[] { double.IsNaN(element.Width), double.IsNaN(element.Height) };
            var (left, right) = Margin(margin.Left, margin.Right, change.X, change.Width, stretched[0] ? 3 : 1, (int)element.HorizontalAlignment);
            var (top, bottom) = Margin(margin.Top, margin.Bottom, change.Y, change.Height, stretched[1] ? 3 : 1, (int)element.VerticalAlignment);
            Size("Width", width, change.Width != 0 && !(stretched[0] && element.HorizontalAlignment == HorizontalAlignment.Stretch));
            Size("Height", height, change.Height != 0 && !(stretched[1] && element.VerticalAlignment == VerticalAlignment.Stretch));
            var sides = new Thickness(left, top, right, bottom);
            if (sides != margin)
            {
                values["Margin"] = string.Join(",", new[] { left, top, right, bottom }.Select(Number));
            }
        }
        return Set(items[change.Id], values);
    }

    /// <summary>Both margins of one direction. The alignments are 0 near, 1 center, 2 far, 3 stretch; with a size stretch is center.</summary>
    static (double Near, double Far) Margin(double near, double far, double move, double grow, int stretch, int alignment) =>
        (alignment == 3 ? stretch : alignment) switch
        {
            0 => (near + move, far),
            2 => (near, far - move - grow),
            3 => (near + move, far - move - grow),
            _ => (near + move + grow / 2, far - move - grow / 2)
        };

    static void OnCanvas(Dictionary<string, string> values, string near, double nearValue, string far, double farValue, double move, double grow)
    {
        if (double.IsNaN(nearValue) && !double.IsNaN(farValue))
        {
            if (move + grow != 0)
            {
                values["Canvas." + far] = Number(farValue - move - grow);
            }
        }
        else if (move != 0)
        {
            values["Canvas." + near] = Number((double.IsNaN(nearValue) ? 0 : nearValue) + move);
        }
    }

    /// <summary>A panel such as StackPanel places its children itself: there an element changes its turn.</summary>
    List<Edit> Reorder(int id, FrameworkElement element, Change change)
    {
        var parent = (FrameworkElement)element.Parent;
        var siblings = (parent is Panel panel ? panel.Children.Cast<object>() : ((ItemsControl)parent).Items.Cast<object>())
            .OfType<FrameworkElement>().Where(e => int.TryParse(e.Uid, out var i) && drawn.ContainsKey(i)).ToList();
        Point Middle(FrameworkElement e) => e.TranslatePoint(new Point(e.RenderSize.Width / 2, e.RenderSize.Height / 2), parent);
        var target = Middle(element) + new Vector(change.X, change.Y);
        var from = siblings.IndexOf(element);
        var to = siblings.IndexOf(siblings.MinBy(e => (Middle(e) - target).Length)!);
        if (to == from)
        {
            return new();
        }
        var start = Indented(items[id].Start); // the line break and the indentation go with it
        var other = items[int.Parse(siblings[to].Uid)];
        return new() { new Edit(start, items[id].End - start, ""),
            new Edit(to < from ? Indented(other.Start) : other.End, 0, text[start..items[id].End]) };
    }

    int Indented(int start)
    {
        while (start > 0 && char.IsWhiteSpace(text[start - 1]))
        {
            start--;
        }
        return start;
    }

    static List<Edit> Set(Item item, Dictionary<string, string> values)
    {
        var result = values.Where(v => item.Values.ContainsKey(v.Key))
            .Select(v => new Edit(item.Values[v.Key].Start, item.Values[v.Key].End - item.Values[v.Key].Start, v.Value)).ToList();
        var added = string.Concat(values.Where(v => !item.Values.ContainsKey(v.Key)).Select(v => $" {v.Key}=\"{v.Value}\""));
        if (added != "")
        {
            result.Add(new Edit(item.AttributesEnd, 0, added));
        }
        return result;
    }

    static string Number(double value) => Math.Round(value, 1).ToString(CultureInfo.InvariantCulture);
}
