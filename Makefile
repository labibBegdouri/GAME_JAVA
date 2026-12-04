JAVAC  = javac
JAVA   = java
JFLAGS = -encoding UTF-8

SRC = EntryPoint.java \
      $(wildcard model/*.java) \
      $(wildcard model/maps/*.java) \
      $(wildcard model/personnages/*.java) \
      $(wildcard model/sac/*.java) \
      $(wildcard model/position/*.java) \
      $(wildcard vue/*.java) \
      $(wildcard controleur/*.java)

BIN  = bin
MAIN = EntryPoint

all:
	mkdir -p $(BIN)
	$(JAVAC) $(JFLAGS) -d $(BIN) $(SRC)
	cp -r assets $(BIN)/

run: all
	$(JAVA) -cp $(BIN) $(MAIN)

console: all
	$(JAVA) -cp $(BIN) $(MAIN) --console

clean:
	rm -rf $(BIN)

.PHONY: all run console clean
