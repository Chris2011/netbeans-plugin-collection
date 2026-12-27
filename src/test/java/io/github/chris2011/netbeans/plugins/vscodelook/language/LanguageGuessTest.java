package io.github.chris2011.netbeans.plugins.vscodelook.language;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** The language of a text that was pasted or is being typed. */
public class LanguageGuessTest {

    private static void is(String file, String text) {
        assertEquals(text, file, LanguageGuess.file(text, true));
    }

    @Test
    public void pastedCode() {
        is("x.java", "package demo;\n\npublic class Box {\n    private int size;\n}\n");
        is("x.java", "public class Main {\n    public static void main(String[] args) {\n        System.out.println(\"hi\");\n    }\n}");
        is("x.java", "    @Override\n    public String toString() {\n        return new Box().name();\n    }\n");
        is("x.cs", "using System;\n\nnamespace Demo\n{\n    public class Box\n    {\n        public string Name { get; set; }\n    }\n}\n");
        is("x.js", "const express = require('express');\nconst app = express();\napp.get('/', (req, res) => {\n  res.send('ok');\n});\n");
        is("x.js", "function add(a, b) {\n  return a + b;\n}\nconsole.log(add(1, 2));\n");
        is("x.ts", "interface User {\n  name: string;\n  age: number;\n}\n\nexport const users: User[] = [];\n");
        is("x.ts", "export function add(a: number, b: number): number {\n  return a + b;\n}\n");
        is("x.py", "import os\n\ndef main():\n    print(os.getcwd())\n\nif __name__ == '__main__':\n    main()\n");
        is("x.go", "package main\n\nimport \"fmt\"\n\nfunc main() {\n\tfmt.Println(\"hi\")\n}\n");
        is("x.rs", "fn main() {\n    let mut n = 1;\n    println!(\"{}\", n);\n}\n");
        is("x.cpp", "#include <iostream>\n\nint main() {\n    std::cout << \"hi\";\n}\n");
        is("x.c", "#include <stdio.h>\n\nint main(void) {\n    printf(\"hi\");\n}\n");
        is("x.kt", "data class User(val name: String)\n\nfun main() {\n    println(User(\"a\"))\n}\n");
        is("x.rb", "require 'json'\n\ndef hello\n  puts 'hi'\nend\n");
        is("x.ps1", "param($Path)\n$files = Get-ChildItem $Path\nWrite-Host $files.Count\n");
        is("x.sh", "if [ -f a.txt ]; then\n  echo \"$HOME\"\nfi\n");
        is("x.sh", "#!/usr/bin/env bash\nls\n");
        is("x.sql", "SELECT id, name\nFROM users\nWHERE id = 1;\n");
        is("x.css", ".box {\n  color: #fff;\n  margin: 4px;\n}\n");
        is("x.scss", "$gap: 4px;\n\n.box {\n  margin: $gap;\n  &:hover {\n    color: red;\n  }\n}\n");
        is("Dockerfile", "FROM node:22\nWORKDIR /app\nCOPY . .\nCMD [\"node\", \"a.js\"]\n");
        is("x.php", "<?php\necho 'hi';\n");
    }

    @Test
    public void dataAndMarkup() {
        is("x.json", "{\"name\": \"demo\", \"version\": 1}");
        is("x.json", "[\n  {\"a\": null}\n]\n");
        is("x.xml", "<?xml version=\"1.0\"?>\n<a/>");
        is("x.xml", "<project xmlns=\"a\">\n  <name>b</name>\n</project>\n");
        is("x.html", "<!DOCTYPE html>\n<html></html>");
        is("x.html", "<div class=\"a\">\n  <p>Text</p>\n</div>\n");
        is("x.vue", "<template>\n  <p>a</p>\n</template>\n<script>\nexport default {}\n</script>\n");
        is("x.yaml", "name: build\non:\n  push:\n    branches: [main]\njobs:\n  - test\n");
        is("x.toml", "[package]\nname = \"demo\"\nversion = \"1\"\n");
        is("x.diff", "diff --git a/a b/a\n--- a/a\n+++ b/a\n");
        is("x.md", "# Demo\n\n- one\n- two\n\nSee [docs](a.md).\n");
        is("x.md", "# Use\n\n```js\nconst a = require('a');\nconsole.log(a);\n```\n");
    }

    @Test
    public void ratherNoneThanAWrongOne() {
        is(null, "");
        is(null, "Hello Bob,\nplease import the list from Anna and print it.\nThanks\n");
        is(null, "Select the file from the list.\n");
        is(null, "Shopping:\nmilk, bread\n12 eggs\n");
        is(null, "{ not json }");
        is(null, "Note: call Anna at 10:30\n");
    }

    /** "package io" would be Go for a moment. */
    @Test
    public void theLineBeingTypedDoesNotCountYet() {
        assertNull(LanguageGuess.file("package main", false));
        assertNull(LanguageGuess.file("import java.util.List;\npackage io", false));
        assertEquals("x.java", LanguageGuess.file("package io.demo;\n\nimport java.util.List;\npub", false));
    }
}
