; What the explorer shows of a file. @<kind>: the whole definition, see SymbolKind; @name, @params, @returns, @id: its label.
(block (new_file (filename) @name) (#not-eq? @name "/dev/null")) @heading
(block (old_file (filename) @name)) @heading
(block (command (filename) @name)) @heading
(source (new_file (filename) @name) @heading)
(hunk (location) @name) @rule
(source (location) @name @rule)
