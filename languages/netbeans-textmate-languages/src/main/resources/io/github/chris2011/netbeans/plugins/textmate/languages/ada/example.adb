-- Ada example program demonstrating basic syntax
with Ada.Text_IO; use Ada.Text_IO;
with Ada.Integer_Text_IO; use Ada.Integer_Text_IO;

procedure Example is
   -- Variable declarations
   Name : String(1..20);
   Last : Natural;
   Age  : Integer := 0;
   
   -- Type declarations
   type Day is (Monday, Tuesday, Wednesday, Thursday, Friday, Saturday, Sunday);
   Today : Day := Monday;
   
   type Temperature_Range is range -273..1000;
   Current_Temp : Temperature_Range := 20;
   
begin
   -- Input/Output operations
   Put_Line("Welcome to Ada programming!");
   Put("Please enter your name: ");
   Get_Line(Name, Last);
   Put("Hello, " & Name(1..Last) & "!");
   
   Put("Enter your age: ");
   Get(Age);
   New_Line;
   
   -- Conditional statements
   if Age < 18 then
      Put_Line("You are a minor.");
   elsif Age >= 18 and Age < 65 then
      Put_Line("You are an adult.");
   else
      Put_Line("You are a senior citizen.");
   end if;
   
   -- Case statement
   case Today is
      when Monday..Friday =>
         Put_Line("It's a weekday.");
      when Saturday | Sunday =>
         Put_Line("It's a weekend!");
   end case;
   
   -- Loop examples
   Put_Line("Counting from 1 to 5:");
   for I in 1..5 loop
      Put(I, Width => 2);
      Put(" ");
   end loop;
   New_Line;
   
   -- While loop
   declare
      Counter : Integer := 1;
   begin
      Put_Line("While loop countdown:");
      while Counter <= 3 loop
         Put_Line("Counter is" & Integer'Image(Counter));
         Counter := Counter + 1;
      end loop;
   end;
   
   -- Exception handling
   begin
      if Current_Temp > 100 then
         raise Constraint_Error with "Temperature too high!";
      end if;
      Put_Line("Temperature is within normal range.");
   exception
      when Constraint_Error =>
         Put_Line("Error: Invalid temperature value!");
   end;
   
   Put_Line("Program completed successfully.");
end Example;