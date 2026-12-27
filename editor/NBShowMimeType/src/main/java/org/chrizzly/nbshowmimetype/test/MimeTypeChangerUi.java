package org.chrizzly.nbshowmimetype.test;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.*;

public class MimeTypeChangerUi extends JFrame {

    private JComboBox<String> mimeTypeComboBox;
    private MimeTypeChanger mimeTypeChanger;

    public MimeTypeChangerUi() {
        setTitle("MIME-Typ ändern");
        setSize(300, 100);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        mimeTypeChanger = new MimeTypeChanger();

        String[] mimeTypes = {"text/plain", "text/x-java", "text/json", "application/x-typescript", "text/html"};
        mimeTypeComboBox = new JComboBox<>(mimeTypes);
        mimeTypeComboBox.addActionListener((ActionEvent e) -> {
            String selectedMimeType = (String) mimeTypeComboBox.getSelectedItem();
            mimeTypeChanger.changeMIMEType(selectedMimeType);
        });

        add(mimeTypeComboBox);
    }
}
