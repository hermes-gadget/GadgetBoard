# SPDX-License-Identifier: GPL-3.0-only
# Linux host benchmark of the same sources as the Android IME.
JNI := ../../app/src/main/jni
include $(JNI)/NativeFileList.mk
CXXFLAGS := -O2 -std=c++17 -MMD -MP
CPPFLAGS := -I$(JNI)/src -I$(JAVA_HOME)/include -I$(JAVA_HOME)/include/linux
LIB := $(JAVA_HOME)/lib/server
OBJ := $(patsubst %.cpp,out/%.o,$(LATIN_IME_CORE_SRC_FILES))

out/native: out/runner.o $(OBJ)
	$(CXX) $^ -L$(LIB) -Wl,-rpath,$(LIB) -ljvm -o $@

out/runner.o: runner.cpp
	mkdir -p $(@D)
	$(CXX) $(CPPFLAGS) $(CXXFLAGS) -c $< -o $@

out/%.o: $(JNI)/src/%.cpp
	@mkdir -p $(@D)
	@$(CXX) $(CPPFLAGS) $(CXXFLAGS) -c $< -o $@

.PHONY: objects
objects: $(OBJ)

-include $(OBJ:.o=.d) out/runner.d
