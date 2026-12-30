using System;
using System.Collections.Generic;
using System.IO;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Markup;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Threading;
using System.Xml.Linq;

/// <summary>Draws XAML with WPF.</summary>
sealed class XamlDesigner : IDesigner
{
    const string Design = "http://schemas.microsoft.com/expression/blend/2008";

    XamlSource? source;

    public XamlDesigner() => _ = new Application { ShutdownMode = ShutdownMode.OnExplicitShutdown };

    public (byte[] Png, List<Box> Boxes) Draw(string text)
    {
        var document = XDocument.Parse(text, LoadOptions.SetLineInfo | LoadOptions.PreserveWhitespace);
        var root = document.Root!;
        source = new XamlSource(text, document);
        double width = Size(root, "Width"), height = Size(root, "Height");
        XamlFilter.Apply(root);
        object? loaded;
        using (var reader = document.CreateReader())
        {
            loaded = XamlReader.Load(reader);
        }
        var picture = Picture(loaded, root.Name.LocalName);
        picture.Uid = "0";
        picture.Measure(new Size(width, height));
        var size = new Size(double.IsInfinity(width) ? picture.DesiredSize.Width : width,
            double.IsInfinity(height) ? picture.DesiredSize.Height : height);
        picture.Arrange(new Rect(size));
        picture.UpdateLayout();
        Dispatcher.CurrentDispatcher.Invoke(() => { }, DispatcherPriority.ContextIdle); // bindings and templates
        var bitmap = new RenderTargetBitmap(Pixels(size.Width), Pixels(size.Height), 96, 96, PixelFormats.Pbgra32);
        bitmap.Render(picture);
        var encoder = new PngBitmapEncoder();
        encoder.Frames.Add(BitmapFrame.Create(bitmap));
        using var png = new MemoryStream();
        encoder.Save(png);
        return (png.ToArray(), source.Boxes(picture));
    }

    public List<Edit> Apply(Change change) => source!.Apply(change);

    static int Pixels(double value) => (int)Math.Clamp(Math.Ceiling(value), 1, 4000);

    static double Size(XElement root, string name)
    {
        var value = root.Attribute(name)?.Value ?? root.Attribute(XName.Get("Design" + name, Design))?.Value;
        return double.TryParse(value, System.Globalization.CultureInfo.InvariantCulture, out var size) ? size : double.PositiveInfinity;
    }

    static FrameworkElement Picture(object? loaded, string name)
    {
        if (loaded is Window window) // a window can only be drawn on the screen, its content anywhere
        {
            var content = window.Content;
            window.Content = null;
            var frame = new ContentControl
            {
                Content = content, Resources = window.Resources, DataContext = window.DataContext,
                FontFamily = window.FontFamily, FontSize = window.FontSize, Foreground = window.Foreground,
                HorizontalContentAlignment = HorizontalAlignment.Stretch, VerticalContentAlignment = VerticalAlignment.Stretch
            };
            return new Border { Background = window.Background ?? Brushes.White, Child = frame };
        }
        return loaded as FrameworkElement ?? throw new InvalidOperationException(name + " has no picture.");
    }
}
