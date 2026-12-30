using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.Drawing;
using System.Linq;
using System.Reflection;
using System.Windows.Forms;
using Microsoft.CodeAnalysis.CSharp;
using Microsoft.CodeAnalysis.CSharp.Syntax;

/// <summary>
/// Carries out InitializeComponent of a form without compiling or running it: only controls of Windows Forms and plain
/// values such as sizes and colors come to life. Everything else, such as resources, events and own classes, is left out.
/// </summary>
sealed class FormsCode
{
    static readonly Assembly Forms = typeof(Control).Assembly;
    static readonly Type[] Parts = { typeof(Control), typeof(ToolStripItem), typeof(ColumnHeader), typeof(DataGridViewColumn),
        typeof(TreeNode), typeof(ListViewItem), typeof(ListViewGroup), typeof(TableLayoutStyle), typeof(DataGridViewCellStyle) };
    static readonly Type[] Values = { typeof(Point), typeof(PointF), typeof(Size), typeof(SizeF), typeof(Rectangle), typeof(Padding),
        typeof(Font), typeof(LinkArea), typeof(decimal) };
    static readonly Type[] Constants = { typeof(Color), typeof(SystemColors), typeof(SystemFonts), typeof(Cursors), typeof(Padding),
        typeof(Point), typeof(Size), typeof(string) };
    // these load something from an address, or need a window of their own
    static readonly HashSet<string> NotCreated = new() { "WebBrowser", "WebBrowserBase", "AxHost", "PrintPreviewControl", "PrintPreviewDialog" };
    static readonly HashSet<string> NotSet = new() { "ImageLocation", "Rtf", "SelectedRtf", "Url", "DataSource", "Visible", "Icon",
        "AutoScaleDimensions", "AutoScaleMode", "FormBorderStyle", "WindowState", "TopMost", "TopLevel", "Opacity", "StartPosition",
        "ShowInTaskbar", "ControlBox", "MaximizeBox", "MinimizeBox", "IsMdiContainer", "TransparencyKey", "Parent", "Region" };
    static readonly Dictionary<string, Type> Known = Forms.GetExportedTypes()
        .Concat(new[] { typeof(Point), typeof(Font), typeof(ContentAlignment) }.SelectMany(t => t.Assembly.GetExportedTypes()))
        .Where(t => t.Namespace is "System.Windows.Forms" or "System.Drawing" && !t.IsNested)
        .GroupBy(t => t.Name).ToDictionary(g => g.Key, g => g.First());

    /// <summary>The controls by the names of their fields, the form itself has the name "".</summary>
    public Dictionary<string, object> Objects { get; } = new();

    /// <summary>The statements about each of them.</summary>
    public Dictionary<string, List<ExpressionStatementSyntax>> Statements { get; } = new();

    public FormsCode(string text, Control root)
    {
        Objects[""] = root;
        var body = CSharpSyntaxTree.ParseText(text).GetRoot().DescendantNodes().OfType<MethodDeclarationSyntax>()
            .FirstOrDefault(m => m.Identifier.Text == "InitializeComponent")?.Body
            ?? throw new InvalidOperationException("There is no method InitializeComponent.");
        foreach (var statement in body.Statements.SelectMany(Flat))
        {
            try
            {
                Run(statement);
            }
            catch (Exception)
            {
                // a value of the project, such as an image: the rest is worth looking at
            }
        }
    }

    static IEnumerable<ExpressionStatementSyntax> Flat(StatementSyntax statement) =>
        statement is BlockSyntax block ? block.Statements.SelectMany(Flat) : new[] { statement }.OfType<ExpressionStatementSyntax>();

    void Run(ExpressionStatementSyntax statement)
    {
        if (statement.Expression is AssignmentExpressionSyntax { RawKind: (int)SyntaxKind.SimpleAssignmentExpression } assignment)
        {
            var path = Path(assignment.Left);
            if (path.Length == 1 && assignment.Right is BaseObjectCreationExpressionSyntax creation && creation is not ImplicitObjectCreationExpressionSyntax
                && Create(((ObjectCreationExpressionSyntax)creation).Type.ToString(), creation) is { } created)
            {
                Objects[path[0]] = created;
                Note(path[0], statement);
                return;
            }
            var (target, owner) = path.Length == 1 ? (Objects[""], "") : (Find(path[..^1]), path[0]);
            Note(owner, statement);
            if (owner != "" || path[^1] is not ("Location" or "MinimumSize"))
            {
                Set(target, path[^1], assignment.Right);
            }
        }
        else if (statement.Expression is InvocationExpressionSyntax { Expression: MemberAccessExpressionSyntax method } call)
        {
            Add(Path(method), call.ArgumentList.Arguments.Select(a => a.Expression).ToList());
        }
    }

    void Note(string name, ExpressionStatementSyntax statement)
    {
        if (!Statements.TryGetValue(name, out var list))
        {
            Statements[name] = list = new();
        }
        list.Add(statement);
    }

    /// <summary>this.panel.Controls.Add is panel, Controls, Add.</summary>
    static string[] Path(ExpressionSyntax expression) => expression switch
    {
        MemberAccessExpressionSyntax { Expression: ThisExpressionSyntax } member => new[] { member.Name.Identifier.Text },
        MemberAccessExpressionSyntax member => Path(member.Expression).Append(member.Name.Identifier.Text).ToArray(),
        IdentifierNameSyntax name => new[] { name.Identifier.Text },
        ParenthesizedExpressionSyntax inner => Path(inner.Expression),
        _ => throw new NotSupportedException()
    };

    object Find(string[] path)
    {
        var start = Objects.ContainsKey(path[0]) ? 1 : 0;
        var current = Objects[start == 1 ? path[0] : ""];
        foreach (var name in path.Skip(start)) // splitContainer1.Panel1, listView1.Items, dataGridView1.DefaultCellStyle
        {
            var next = NotSet.Contains(name) ? null : Property(current, name)?.GetValue(current);
            current = next is Control or System.Collections.IList or ToolStripItem or DataGridViewCellStyle or FlatButtonAppearance ? next
                : throw new NotSupportedException();
        }
        return current;
    }

    static PropertyInfo? Property(object target, string name) => target.GetType()
        .GetProperties(BindingFlags.Public | BindingFlags.Instance).Where(p => p.Name == name && p.GetIndexParameters().Length == 0)
        .OrderByDescending(p => p.DeclaringType!.IsSubclassOf(typeof(Control))).FirstOrDefault();

    void Set(object target, string name, ExpressionSyntax value)
    {
        if (!NotSet.Contains(name) && Property(target, name) is { CanWrite: true } property)
        {
            property.SetValue(target, Value(value, property.PropertyType));
        }
    }

    /// <summary>Add and AddRange of the controls, items, columns and styles, no other method.</summary>
    void Add(string[] path, List<ExpressionSyntax> arguments)
    {
        if (path.Length < 2 || path[^1] is not ("Add" or "AddRange") || Find(path[..^1]) is not System.Collections.IList list)
        {
            return;
        }
        var items = path[^1] == "AddRange" ? (Array)Value(arguments[0], typeof(object[]))! : new[] { Value(arguments[0], typeof(object)) };
        foreach (var item in items)
        {
            if (item is null || item is string && list is not (ComboBox.ObjectCollection or ListBox.ObjectCollection))
            {
                continue;
            }
            list.Add(item);
            if (list is TableLayoutControlCollection table && arguments.Count == 3 && item is Control control)
            {
                table.Container.SetCellPosition(control, new TableLayoutPanelCellPosition(
                    (int)Value(arguments[1], typeof(int))!, (int)Value(arguments[2], typeof(int))!));
            }
        }
    }

    /// <summary>A control, or a box with the name of an unknown one. Null when it is nothing to look at.</summary>
    object? Create(string name, BaseObjectCreationExpressionSyntax creation)
    {
        var simple = name.Split('.')[^1];
        if (Known.TryGetValue(simple, out var type) && (name == simple || name == type.FullName || name == "global::" + type.FullName))
        {
            if (NotCreated.Contains(simple) || typeof(Form).IsAssignableFrom(type))
            {
                return Placeholder(simple);
            }
            return Parts.Any(p => p.IsAssignableFrom(type)) ? Activate(type, creation) : null;
        }
        return name.StartsWith("System.") || simple is "Container" or "ComponentResourceManager" ? null : Placeholder(simple);
    }

    static Label Placeholder(string name) => new()
    {
        Text = name, BorderStyle = BorderStyle.FixedSingle, ForeColor = Color.Gray, TextAlign = ContentAlignment.MiddleCenter
    };

    object Activate(Type type, BaseObjectCreationExpressionSyntax creation)
    {
        var arguments = creation.ArgumentList?.Arguments.Select(a => a.Expression).ToList() ?? new();
        if (arguments.Count == 0)
        {
            return Activator.CreateInstance(type)!;
        }
        foreach (var constructor in type.GetConstructors().Where(c => c.GetParameters().Length == arguments.Count))
        {
            var types = constructor.GetParameters().Select(p => p.ParameterType).ToArray();
            if (types.Any(t => t.FullName is "System.IntPtr" or "System.IO.Stream" or "System.ComponentModel.IContainer" || typeof(Delegate).IsAssignableFrom(t)))
            {
                continue;
            }
            try
            {
                return constructor.Invoke(arguments.Select((a, i) => Value(a, types[i])).ToArray());
            }
            catch (Exception ex) when (ex is ArgumentException or InvalidCastException or FormatException or NotSupportedException or OverflowException)
            {
                // another constructor
            }
        }
        throw new NotSupportedException();
    }

    object? Value(ExpressionSyntax expression, Type wanted) => Convert(Value(expression), wanted);

    static object? Convert(object? value, Type wanted)
    {
        var type = Nullable.GetUnderlyingType(wanted) ?? wanted;
        if (value == null || type.IsInstanceOfType(value))
        {
            return value;
        }
        if (type.IsArray && value is object?[] items)
        {
            var array = Array.CreateInstance(type.GetElementType()!, items.Length);
            for (var i = 0; i < items.Length; i++)
            {
                array.SetValue(Convert(items[i], type.GetElementType()!), i);
            }
            return array;
        }
        if (type.IsEnum || !type.IsPrimitive && type != typeof(decimal) || value is not IConvertible || value is string)
        {
            throw new InvalidCastException();
        }
        return System.Convert.ChangeType(value, type, System.Globalization.CultureInfo.InvariantCulture);
    }

    object? Value(ExpressionSyntax expression)
    {
        switch (expression)
        {
            case LiteralExpressionSyntax literal:
                return literal.Token.Value;
            case ParenthesizedExpressionSyntax inner:
                return Value(inner.Expression);
            case CastExpressionSyntax cast:
                var value = Value(cast.Expression);
                return cast.Type.ToString() == "byte" ? Convert(value, typeof(byte)) : value;
            case PrefixUnaryExpressionSyntax { RawKind: (int)SyntaxKind.UnaryMinusExpression } minus:
                return Value(minus.Operand) switch { int i => -i, float f => -f, double d => -d, _ => throw new NotSupportedException() };
            case BinaryExpressionSyntax { RawKind: (int)SyntaxKind.BitwiseOrExpression } or:
                var left = Value(or.Left)!;
                return left is Enum ? Enum.ToObject(left.GetType(), System.Convert.ToInt64(left) | System.Convert.ToInt64(Value(or.Right)))
                    : throw new NotSupportedException();
            case BinaryExpressionSyntax { RawKind: (int)SyntaxKind.AddExpression } plus:
                return Value(plus.Left) is string text ? text + Value(plus.Right) : throw new NotSupportedException();
            case ArrayCreationExpressionSyntax { Initializer: { } initializer }:
                return initializer.Expressions.Select(Value).ToArray();
            case ImplicitArrayCreationExpressionSyntax array:
                return array.Initializer.Expressions.Select(Value).ToArray();
            case ObjectCreationExpressionSyntax creation when Values.Concat(Parts).Any(t => t.Name == creation.Type.ToString().Split('.')[^1])
                    || Known.TryGetValue(creation.Type.ToString().Split('.')[^1], out var part) && Parts.Any(p => p.IsAssignableFrom(part)):
                var name = creation.Type.ToString().Split('.')[^1];
                return name is "Decimal" ? new decimal((int[])Value(creation.ArgumentList!.Arguments[0].Expression, typeof(int[]))!)
                    : Values.Contains(Known.GetValueOrDefault(name)) ? Activate(Known[name], creation) : Create(creation.Type.ToString(), creation);
            case InvocationExpressionSyntax { Expression: MemberAccessExpressionSyntax { Name.Identifier.Text: "FromArgb" } } color:
                var parts = color.ArgumentList.Arguments.Select(a => (int)Convert(Value(a.Expression), typeof(int))!).ToArray();
                return parts.Length switch { 3 => Color.FromArgb(parts[0], parts[1], parts[2]),
                    4 => Color.FromArgb(parts[0], parts[1], parts[2], parts[3]), _ => throw new NotSupportedException() };
            case MemberAccessExpressionSyntax or IdentifierNameSyntax:
                return Member(Path(expression));
            default:
                throw new NotSupportedException();
        }
    }

    /// <summary>A control of the form, a value of an enumeration or a color.</summary>
    object? Member(string[] path)
    {
        if (path.Length == 1)
        {
            return Objects.TryGetValue(path[0], out var found) ? found : throw new NotSupportedException();
        }
        if (path is [.., "string" or "String", "Empty"])
        {
            return "";
        }
        if (!Known.TryGetValue(path[^2], out var type) || path.Length > 2 && string.Join(".", path[..^1]) != type.FullName)
        {
            throw new NotSupportedException();
        }
        return type.IsEnum ? Enum.Parse(type, path[^1]) : !Constants.Contains(type) ? throw new NotSupportedException()
            : type.GetProperty(path[^1], BindingFlags.Public | BindingFlags.Static)?.GetValue(null)
            ?? type.GetField(path[^1], BindingFlags.Public | BindingFlags.Static)?.GetValue(null) ?? throw new NotSupportedException();
    }
}
