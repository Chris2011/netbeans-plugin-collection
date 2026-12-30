using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Linq;
using System.Windows.Forms;
using Microsoft.CodeAnalysis.CSharp.Syntax;

/// <summary>Draws the form that a *.Designer.cs file describes, with Windows Forms.</summary>
sealed class FormsDesigner : IDesigner
{
    /// <summary>Has to be shown to be drawn, so it is far outside of the screen.</summary>
    sealed class Surface : Form
    {
        protected override bool ShowWithoutActivation => true;

        protected override CreateParams CreateParams
        {
            get
            {
                var parameters = base.CreateParams;
                parameters.ExStyle |= 0x08000080; // no activation, not among the windows of Alt+Tab
                return parameters;
            }
        }
    }

    static readonly Point Outside = new(-32000, -32000);

    Surface? surface;
    FormsCode? code;
    List<(string Name, Control Control)> drawn = new();
    string text = "";

    public FormsDesigner()
    {
        Application.SetUnhandledExceptionMode(UnhandledExceptionMode.ThrowException); // no dialog
        Application.EnableVisualStyles();
    }

    public (byte[] Png, List<Box> Boxes) Draw(string text)
    {
        var form = new Surface { FormBorderStyle = FormBorderStyle.None, AutoScaleMode = AutoScaleMode.None, ShowInTaskbar = false,
            StartPosition = FormStartPosition.Manual, Location = Outside };
        try
        {
            if (text.Contains("SizeF(6F, 13F)")) // laid out with the font of .NET Framework
            {
                form.Font = new Font("Microsoft Sans Serif", 8.25F);
            }
            var read = new FormsCode(text, form);
            form.Location = Outside; // the file may have moved it
            form.Show();
            Application.DoEvents();
            surface?.Dispose();
            (surface, code, this.text) = (form, read, text);
        }
        catch
        {
            form.Dispose(); // the last one can still be changed
            throw;
        }
        drawn = code.Objects.Where(o => o.Value is Control { Visible: true } control
                && (control == form || form.Contains(control)) && code.Statements.ContainsKey(o.Key))
            .Select(o => (o.Key, (Control)o.Value)).OrderBy(o => Depth(o.Item2)).ToList();
        return (Png(form), drawn.Select((d, id) => Box(d.Name, d.Control, id)).ToList());
    }

    static byte[] Png(Form form)
    {
        using var bitmap = new Bitmap(Math.Clamp(form.Width, 1, 4000), Math.Clamp(form.Height, 1, 4000));
        form.DrawToBitmap(bitmap, new Rectangle(Point.Empty, bitmap.Size));
        using var png = new MemoryStream();
        bitmap.Save(png, ImageFormat.Png);
        return png.ToArray();
    }

    /// <summary>What is inside of something comes later, and so does what lies on top.</summary>
    static int Depth(Control control)
    {
        var depth = 0;
        for (var parent = control.Parent; parent != null; parent = parent.Parent)
        {
            depth += 1000;
        }
        return depth - (control.Parent?.Controls.GetChildIndex(control) ?? 0);
    }

    Box Box(string name, Control control, int id)
    {
        var place = control == surface ? Point.Empty : surface!.PointToClient(control.Parent!.PointToScreen(control.Location));
        return new Box(id, name == "" ? "Form" : name, code!.Statements[name][0].SpanStart, place.X, place.Y, control.Width, control.Height);
    }

    public List<Edit> Apply(Change change)
    {
        var (name, control) = drawn[change.Id];
        var result = new List<Edit>();
        if (name == "")
        {
            Resize(result, name, "ClientSize", control.ClientSize, change);
            return result;
        }
        if (control.Dock != DockStyle.None || control.Parent is FlowLayoutPanel or TableLayoutPanel or SplitContainer or TabControl)
        {
            return result; // its container places it
        }
        if (change.X != 0 || change.Y != 0)
        {
            Set(result, name, "Location", "Point", control.Left + (int)change.X, control.Top + (int)change.Y);
        }
        if (change.Width != 0 || change.Height != 0)
        {
            Resize(result, name, "Size", control.Size, change);
            if (Value(name, "AutoSize") is LiteralExpressionSyntax { Token.Text: "true" } automatic)
            {
                result.Add(new Edit(automatic.SpanStart, automatic.Span.Length, "false")); // else the size has no effect
            }
        }
        return result;
    }

    void Resize(List<Edit> result, string name, string property, Size old, Change change)
    {
        if (change.Width != 0 || change.Height != 0)
        {
            Set(result, name, property, "Size", Math.Max(1, old.Width + (int)change.Width), Math.Max(1, old.Height + (int)change.Height));
        }
    }

    /// <summary>The value of the last statement that sets the property.</summary>
    ExpressionSyntax? Value(string name, string property) => code!.Statements[name].Select(s => s.Expression)
        .OfType<AssignmentExpressionSyntax>().LastOrDefault(a => IsProperty(a.Left.ToString(), name, property))?.Right;

    static bool IsProperty(string left, string name, string property)
    {
        var path = left.StartsWith("this.") ? left[5..] : left;
        return path == (name == "" ? property : name + "." + property);
    }

    void Set(List<Edit> result, string name, string property, string type, int first, int second)
    {
        if (Value(name, property) is BaseObjectCreationExpressionSyntax { ArgumentList.Arguments: { Count: 2 } arguments })
        {
            result.Add(new Edit(arguments[0].SpanStart, arguments[0].Span.Length, first.ToString()));
            result.Add(new Edit(arguments[1].SpanStart, arguments[1].Span.Length, second.ToString()));
            return;
        }
        var last = code!.Statements[name][^1]; // a new line below the others, written as they are
        var line = text.LastIndexOf('\n', last.SpanStart) + 1;
        var self = last.ToString().StartsWith("this.") ? "this." : "";
        result.Add(new Edit(last.Span.End, 0, "\n" + text[line..last.SpanStart] + self + (name == "" ? "" : name + ".") + property
            + $" = new System.Drawing.{type}({first}, {second});"));
    }
}
