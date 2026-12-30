package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables.DotnetSdk;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer.DesignerProcess.InvalidSourceException;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer.DesignerProcess.Picture;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.swing.text.DefaultStyledDocument;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.openide.util.BaseUtilities;

/** Draws with the real WPF and Windows Forms, so only on Windows with a .NET SDK. */
public class DesignerProcessTest {

    private static final String WPF = "xmlns='http://schemas.microsoft.com/winfx/2006/xaml/presentation' "
            + "xmlns:x='http://schemas.microsoft.com/winfx/2006/xaml' xmlns:s='clr-namespace:System;assembly=System.Runtime' "
            + "xmlns:io='clr-namespace:System.IO;assembly=System.Runtime' xmlns:local='clr-namespace:App'";

    @ClassRule
    public static final TemporaryFolder TEMP = new TemporaryFolder();
    private static DesignerProcess xaml;

    @BeforeClass
    public static void start() {
        assumeTrue(BaseUtilities.isWindows() && DotnetSdk.newest() >= 7);
        xaml = new DesignerProcess(TEMP.getRoot(), "xaml");
    }

    @AfterClass
    public static void stop() {
        if (xaml != null) {
            xaml.close();
        }
    }

    private static String window(String content) {
        return "<Window x:Class='App.Main' Loaded='OnLoaded' Width='100' Height='50' " + WPF + ">" + content + "</Window>";
    }

    /** Draws, changes the last element and returns the new text. */
    private static String changed(DesignerProcess designer, String text, Rectangle change) throws Exception {
        Picture picture = designer.draw(text);
        DefaultStyledDocument document = new DefaultStyledDocument();
        document.insertString(0, text, null);
        assertTrue(VisualElement.apply(document, text, designer.change(picture.boxes().size() - 1, change)));
        return document.getText(0, document.getLength());
    }

    private static BufferedImage draw(String window) throws Exception {
        return xaml.draw(window(window)).image();
    }

    @Test
    public void drawsStylesAndOwnControls() throws Exception {
        String button = "<Button Background='Red' Click='OnClick'/>";
        BufferedImage image = draw(button);
        assertEquals(100, image.getWidth());
        assertEquals(0xffff0000, image.getRGB(5, 5));
        image = draw("<Window.Resources><Style TargetType='Button'><Setter Property='Margin' Value='10'/></Style></Window.Resources>" + button);
        assertEquals("the margin of the style", 0xffffffff, image.getRGB(5, 5));
        assertEquals("the frame of the box", 0xff808080, draw("<local:Card/>").getRGB(0, 5));
    }

    @Test
    public void saysWhatIsWrongAndGoesOn() throws Exception {
        assertThrows(InvalidSourceException.class, () -> draw("<Grid>"));
        assertThrows(InvalidSourceException.class, () -> draw("<Buton/>"));
        draw("<Button/>");
    }

    @Test
    public void movesInTheSource() throws Exception {
        assertEquals("a > in a value", window("<Grid><Button Content='>' Margin=\"5,2,-5,-2\"/></Grid>"),
                changed(xaml, window("<Grid><Button Content='>'/></Grid>"), new Rectangle(5, 2, 0, 0)));
        assertEquals(window("<Canvas><Button Width='30' Canvas.Left='14'/></Canvas>"),
                changed(xaml, window("<Canvas><Button Width='20' Canvas.Left='10'/></Canvas>"), new Rectangle(4, 0, 10, 0)));
        assertEquals("another turn", window("<StackPanel><Label Content='b'/><Button Content='a'/></StackPanel>"),
                changed(xaml, window("<StackPanel><Button Content='a'/><Label Content='b'/></StackPanel>"), new Rectangle(0, -20, 0, 0)));
    }

    private static final String FORM = """
            partial class Form1 {
                private void InitializeComponent() {
                    this.ok = new System.Windows.Forms.Button();
                    this.ok.Location = new System.Drawing.Point(10, 20);
                    this.ok.BackColor = System.Drawing.Color.Red;
                    this.ok.FlatStyle = System.Windows.Forms.FlatStyle.Flat;
                    this.ok.Image = ((System.Drawing.Image)(resources.GetObject("ok.Image")));
                    this.ok.Click += new System.EventHandler(this.ok_Click);
                    this.box = new System.Windows.Forms.PictureBox();
                    this.box.Image = System.Drawing.Image.FromFile("%s");
                    this.ClientSize = new System.Drawing.Size(200, 100);
                    this.Controls.Add(this.ok);
                }
            }
            """;

    @Test
    public void windowsForms() throws Exception {
        try (DesignerProcess forms = new DesignerProcess(TEMP.getRoot(), "forms")) {
            Picture picture = forms.draw(FORM);
            assertEquals(200, picture.image().getWidth());
            assertEquals(0xffff0000, picture.image().getRGB(15, 25));
            assertEquals("ok", picture.boxes().get(1).name());
            String moved = changed(forms, FORM, new Rectangle(5, -5, 0, 0));
            assertEquals(FORM.replace("Point(10, 20)", "Point(15, 15)"), moved);
            assertTrue("a size of its own below the other properties", changed(forms, moved, new Rectangle(0, 0, 25, 7)).contains(
                    "\"ok.Image\")));\n        this.ok.Size = new System.Drawing.Size(100, 30);"));
            assertThrows(InvalidSourceException.class, () -> forms.draw("class A { }"));
        }
    }

    @Test
    public void handlesOfTheCanvas() {
        Dimension size = new Dimension(50, 20);
        assertEquals("upper left", new Rectangle(3, 4, -3, -4), DesignCanvas.change(0, 3, 4, size));
        assertEquals("right", new Rectangle(0, 0, 3, 0), DesignCanvas.change(5, 3, 4, size));
        assertEquals("never empty", new Rectangle(49, 0, -49, 0), DesignCanvas.change(3, 90, 0, size));
    }

    /** Without the filter each of these writes the file. */
    @Test
    public void runsNoCode() throws Exception {
        File file = new File(TEMP.getRoot(), "ran.txt");
        String provider = "<ObjectDataProvider ObjectType='{x:Type io:File}' MethodName='WriteAllText'><ObjectDataProvider.MethodParameters>"
                + "<s:String>" + file + "</s:String><s:String>x</s:String></ObjectDataProvider.MethodParameters></ObjectDataProvider>";
        draw("<TextBlock><TextBlock.Text><Binding><Binding.Source>" + provider + "</Binding.Source></Binding></TextBlock.Text></TextBlock>");
        draw("<StackPanel><StackPanel.Tag><io:FileStream x:FactoryMethod='io:File.Create'><x:Arguments><x:String>" + file
                + "</x:String></x:Arguments></io:FileStream></StackPanel.Tag></StackPanel>");
        draw("<StackPanel><StackPanel.Tag><io:StreamWriter><x:Arguments><x:String>" + file
                + "</x:String></x:Arguments></io:StreamWriter></StackPanel.Tag></StackPanel>");
        assertFalse(file.exists());
    }
}
