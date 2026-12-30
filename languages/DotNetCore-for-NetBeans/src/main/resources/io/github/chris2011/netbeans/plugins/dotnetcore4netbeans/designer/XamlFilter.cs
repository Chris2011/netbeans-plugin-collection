using System;
using System.Collections.Generic;
using System.Linq;
using System.Reflection;
using System.Text.RegularExpressions;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Data;
using System.Windows.Documents;
using System.Windows.Media.Animation;
using System.Xml.Linq;

/// <summary>
/// Lets only what draws through: XAML can create any object and call any method, and looking at a file must not run it.
/// XamlReader has a restriction of its own, but it drops styles too. Everything here is a list of what is allowed.
/// </summary>
static class XamlFilter
{
    static readonly XNamespace Wpf = "http://schemas.microsoft.com/winfx/2006/xaml/presentation";
    static readonly XNamespace X = "http://schemas.microsoft.com/winfx/2006/xaml";
    static readonly HashSet<string> Ignored = new() {
        "http://schemas.microsoft.com/expression/blend/2008", "http://schemas.openxmlformats.org/markup-compatibility/2006" };
    static readonly HashSet<string> Extensions = new() { "Binding", "MultiBinding", "RelativeSource", "StaticResource", "DynamicResource",
        "TemplateBinding", "BindingExtension", "StaticResourceExtension", "DynamicResourceExtension", "TemplateBindingExtension" };
    static readonly HashSet<string> XExtensions = new() { "Type", "Static", "Null", "TypeExtension", "StaticExtension", "NullExtension" };
    static readonly HashSet<string> Values = new() { "String", "Boolean", "Int32", "Double" };
    static readonly HashSet<string> Placed = new() {
        "Uid", "Width", "Height", "MinWidth", "MinHeight", "Margin", "HorizontalAlignment", "VerticalAlignment" };
    static readonly HashSet<string> Shown = new() { "Text", "Content", "Header", "ToolTip", "Title", "Tag" };
    static readonly Type[] Drawing = { typeof(FrameworkElement), typeof(FrameworkContentElement), typeof(Freezable), typeof(FrameworkTemplate),
        typeof(Style), typeof(Setter), typeof(TriggerBase), typeof(Condition), typeof(BeginStoryboard), typeof(ViewBase),
        typeof(GridViewColumn), typeof(DataGridColumn), typeof(ResourceDictionary), typeof(BindingBase), typeof(RelativeSource),
        typeof(GroupStyle), typeof(StaticResourceExtension), typeof(DynamicResourceExtension) };
    // these load documents, pages or media from an address
    static readonly HashSet<string> Loading = new() { "Frame", "WebBrowser", "MediaElement", "MediaTimeline", "NavigationWindow",
        "PageContent", "DocumentReference", "PixelShader" };
    static readonly ILookup<string, Type> Types = new[] { typeof(Window).Assembly, typeof(UIElement).Assembly, typeof(DependencyObject).Assembly }
        .SelectMany(a => a.GetExportedTypes()).Where(t => t.Namespace!.StartsWith("System.Windows")).ToLookup(t => t.Name);

    public static void Apply(XElement root)
    {
        foreach (var element in root.DescendantsAndSelf().ToList())
        {
            if (element != root && element.Parent == null)
            {
                continue; // went with its parent
            }
            var name = element.Name.LocalName;
            if (element.Name.Namespace == Wpf ? !IsDrawing(name) : !IsValue(element.Name))
            {
                if (element == root)
                {
                    throw new InvalidOperationException(name + " has no picture.");
                }
                Replace(element);
                continue;
            }
            element.Attributes().Where(a => !a.IsNamespaceDeclaration && !IsAllowed(element, a)).Remove();
        }
    }

    /// <summary>Whether it can be something in the picture.</summary>
    public static bool IsElement(XName name) => !name.LocalName.Contains('.') && (name.Namespace == Wpf
        ? Types[name.LocalName].Any(t => typeof(FrameworkElement).IsAssignableFrom(t)) : name.NamespaceName.StartsWith("clr-namespace:"));

    static bool IsDrawing(string name)
    {
        var parts = name.Split('.');
        if (parts.Length == 2) // a property, its value is an element of its own
        {
            return !IsAddress(parts[0], parts[1]);
        }
        return !Loading.Contains(name) && (!Types.Contains(name) // a typing error: the reader says so
            || Types[name].All(t => Drawing.Any(d => d.IsAssignableFrom(t))));
    }

    static bool IsValue(XName name) => Values.Contains(name.LocalName)
        && (name.Namespace == X || name.NamespaceName.StartsWith("clr-namespace:System;assembly="))
        || name == X + "Null" || name == X + "Static" || name == X + "Type";

    static bool IsAddress(string type, string property) =>
        property.EndsWith("Uri") || property is "UriSource" or "Source" && type is not ("Image" or "Binding" or "CollectionViewSource");

    static bool IsAllowed(XElement element, XAttribute attribute)
    {
        var name = attribute.Name;
        if (name.Namespace == X)
        {
            return name.LocalName is "Key" or "Name" or "Shared"
                || element.Name.Namespace == X && name.LocalName is "TypeName" or "Member";
        }
        if (Ignored.Contains(name.NamespaceName) || name.Namespace == XNamespace.Xml)
        {
            return true;
        }
        var parts = name.LocalName.Split('.');
        return name.Namespace == XNamespace.None && !IsAddress(element.Name.LocalName, parts[^1]) && !IsEvent(element, parts)
            && AreExtensionsAllowed(element, attribute.Value)
            && (Shown.Contains(name.LocalName) || !attribute.Value.Contains("://") && !attribute.Value.StartsWith(@"\\"));
    }

    /// <summary>{Name ...} creates an object too, also inside another one.</summary>
    static bool AreExtensionsAllowed(XElement element, string value)
    {
        if (!value.TrimStart().StartsWith('{') || value.StartsWith("{}"))
        {
            return true;
        }
        return Regex.Matches(value, @"\{\s*([^\s{},=]*)").Select(m => m.Groups[1].Value).All(token =>
        {
            if (token == "" || char.IsAsciiDigit(token[0])) // of a format such as {}{0:N2}
            {
                return true;
            }
            var parts = token.Split(':');
            var space = parts.Length == 1 ? element.GetDefaultNamespace() : element.GetNamespaceOfPrefix(parts[0]);
            return space == Wpf && Extensions.Contains(parts[^1]) || space == X && XExtensions.Contains(parts[^1]);
        });
    }

    static bool IsEvent(XElement element, string[] name) => Types[name.Length == 2 ? name[0] : element.Name.LocalName]
        .Any(t => t.GetEvent(name[^1], BindingFlags.Public | BindingFlags.Instance | BindingFlags.FlattenHierarchy) != null
            || t.GetField(name[^1] + "Event", BindingFlags.Public | BindingFlags.Static) != null);

    /// <summary>A control of the project becomes a box with its name, everything else goes.</summary>
    static void Replace(XElement element)
    {
        var name = element.Name.LocalName;
        var parent = element.Parent!;
        var visible = parent.Name.Namespace == Wpf && Types[parent.Name.LocalName].Any(t => typeof(FrameworkElement).IsAssignableFrom(t));
        if (!element.Name.NamespaceName.StartsWith("clr-namespace:") || name.Contains('.') || !visible)
        {
            element.Remove();
            return;
        }
        var kept = element.Attributes().Where(a => a.Name.Namespace == XNamespace.None && !a.Value.Contains('{')
            && (Placed.Contains(a.Name.LocalName) || a.Name.LocalName.StartsWith("Grid.") || a.Name.LocalName.StartsWith("Canvas.")
                || a.Name.LocalName == "DockPanel.Dock")).ToList();
        element.ReplaceWith(new XElement(Wpf + "Border", kept, new XAttribute("BorderBrush", "Gray"), new XAttribute("BorderThickness", "1"),
            new XElement(Wpf + "TextBlock", new XAttribute("Foreground", "Gray"), new XAttribute("Margin", "4"), new XAttribute("Text", name))));
    }
}
