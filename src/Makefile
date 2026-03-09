MAIN_CLASS = Main

CLASSPATH = .:$(shell echo *.jar | tr ' ' ':')

JAVAC = javac
JAVA = java

SOURCES = $(wildcard *.java)

build:
	$(JAVAC) -cp $(CLASSPATH) -d . $(SOURCES)

run: build
	$(JAVA) -cp $(CLASSPATH) $(MAIN_CLASS) $(ARGS)

clean:
	rm -f *.class

.PHONY: build run clean
.DEFAULT_GOAL := build
