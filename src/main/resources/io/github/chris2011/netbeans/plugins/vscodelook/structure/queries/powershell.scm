; What the explorer shows of a file. @<kind>: the whole definition, see SymbolKind; @name, @params, @returns, @id: its label.
(class_statement . (simple_name) @name) @class
(enum_statement . (simple_name) @name) @enum
(enum_member . (simple_name) @name) @member
(class_method_definition (type_literal)? @returns (simple_name) @name (class_method_parameter_list)? @params) @method
(class_property_definition (type_literal)? @returns (variable) @name) @field
(function_statement (function_name) @name (function_parameter_declaration)? @params) @function
(program (statement_list (pipeline (assignment_expression (left_assignment_expression) @name) @variable))
    (#match? @name "^(\\[.*\\] *)?[$][A-Za-z0-9_:]+$"))
