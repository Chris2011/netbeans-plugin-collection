package io.github.chris2011.netbeans.plugins.android.layout;

import java.util.List;

/** A view that can be put into a layout. */
enum PaletteItem {
    TEXT("TextView", true, "android:text=\"TextView\""),
    BUTTON("Button", true, "android:text=\"Button\""),
    INPUT("EditText", false, "android:hint=\"EditText\"", "android:inputType=\"text\""),
    IMAGE("ImageView", true, "android:src=\"@android:drawable/ic_menu_gallery\"", "android:contentDescription=\"@null\""),
    CHECK("CheckBox", true, "android:text=\"CheckBox\""),
    RADIO("RadioButton", true, "android:text=\"RadioButton\""),
    SWITCH("Switch", true, "android:text=\"Switch\""),
    SPINNER("Spinner", false),
    SEEK("SeekBar", false),
    PROGRESS("ProgressBar", true),
    WEB("WebView", false),
    VERTICAL("LinearLayout", "LinearLayout (vertical)", false, "android:orientation=\"vertical\""),
    HORIZONTAL("LinearLayout", "LinearLayout (horizontal)", false, "android:orientation=\"horizontal\""),
    FRAME("FrameLayout", false),
    SCROLL("ScrollView", false),
    RADIO_GROUP("RadioGroup", false),
    CONSTRAINT("androidx.constraintlayout.widget.ConstraintLayout", "ConstraintLayout", false),
    RECYCLER("androidx.recyclerview.widget.RecyclerView", "RecyclerView", false);

    private static final List<String> OTHER_GROUPS = List.of("ScrollView", "HorizontalScrollView", "RadioGroup", "CardView", "MaterialCardView",
            "NestedScrollView", "ViewFlipper", "ViewSwitcher", "TableRow", "Toolbar", "merge");

    private final String tag;
    private final String label;
    private final boolean narrow;
    private final String[] attributes;

    PaletteItem(String tag, boolean narrow, String... attributes) {
        this(tag, tag, narrow, attributes);
    }

    PaletteItem(String tag, String label, boolean narrow, String... attributes) {
        this.tag = tag;
        this.label = label;
        this.narrow = narrow;
        this.attributes = attributes;
    }

    /** @param constrained inside a ConstraintLayout, where a view without constraints jumps to the corner in the app */
    String xml(boolean constrained) {
        StringBuilder xml = new StringBuilder("<" + tag);
        xml.append("\n    android:layout_width=\"").append(narrow ? "wrap_content" : "match_parent").append('"');
        xml.append("\n    android:layout_height=\"wrap_content\"");
        for (String attribute : attributes) {
            xml.append("\n    ").append(attribute);
        }
        if (constrained) {
            xml.append("\n    app:layout_constraintStart_toStartOf=\"parent\"\n    app:layout_constraintTop_toTopOf=\"parent\"");
        }
        return xml.append(" />").toString();
    }

    static boolean isGroup(String elementName) {
        String name = elementName.substring(elementName.lastIndexOf('.') + 1);
        return name.endsWith("Layout") || OTHER_GROUPS.contains(name);
    }

    @Override
    public String toString() {
        return label;
    }
}
