*PROMPT*


The goal is to create, using Kotlin, a JetBrains plugin that emulates a small subset of Emacs
functionality. It should have all the main keymaps. It should have the ability to handle simple
macros and command repeats.


Escape == Meta key. The facility to change the default META key should exist.
This will be helpful on macOS. If the menu in the settings for this plugin allows
the user to select a key on the keyboard and have that be META it will save a lot of frustration.
Also allow for resetting to the default META key. THe default META is Escape.

**KeyMap**

It's important that the following exist and have the following defaults:

* Incremental search: control-s
* Mark region: control-space
* Copy region: META-w
* Cut region: control-w
* Forward One Word: META-f
* Backward One Word: META-b
* Delete Next Word: META-d
* Kill Line: control-k
* UNDO: control-shift-_
* Capitalize next word: META-c
* Lower case entire next word: META-l
* Upper case entire word: META-u
* Query-Replace: META-SHIFT-% (will replace the word the cursor is on by default. User enters the replacement word)




**Macros**

The ability to create a macro:

First select control-(. Executes some keyboard commands and typing. control-)
That will save the macro. No need to save the macro. A new macro overwrites the old one.

To execute: control-e

There is only one active macro. It does not need to be saved across sessions.


**Command Repeats**


To execute the next command the following sequence is executed:

META-<number to repeat command>  <command to repeat>


Example: META-10 META-F

That will go forward 10 words.

IF the next command is control-e then it executes the macro that many times:

Example: META-10 control-e

Execute the last created macro 10 times.

