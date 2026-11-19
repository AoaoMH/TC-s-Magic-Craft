package tc.magiccraft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.Utf8Entry;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

class ArchitectureTest {
    private static final String CORE = "tc/magiccraft/core/";
    private static final String CONTENT = "tc/magiccraft/content/";
    private static final String CLIENT = "tc/magiccraft/client/";

    @Test
    void coreDoesNotReferenceContent() throws IOException {
        assertEquals(List.of(), violations(CORE, CONTENT));
    }

    @Test
    void commonCodeDoesNotReferenceClient() throws IOException {
        List<String> found = new ArrayList<>();
        for (CompiledClass compiled : compiledClasses()) {
            if (!compiled.name().startsWith(CLIENT)) {
                found.addAll(compiled.referencesTo(CLIENT));
            }
        }
        assertEquals(List.of(), found);
    }

    @Test
    void contentPacksDoNotReferenceEachOther() throws IOException {
        List<CompiledClass> classes = compiledClasses();
        Set<String> packs = new LinkedHashSet<>();
        for (CompiledClass compiled : classes) {
            String pack = contentPackOf(compiled.name());
            if (pack != null) {
                packs.add(pack);
            }
        }
        packs.add("wizarding");
        packs.add("arcana");

        List<String> found = new ArrayList<>();
        for (CompiledClass compiled : classes) {
            String ownPack = contentPackOf(compiled.name());
            if (ownPack == null) {
                continue;
            }
            for (String otherPack : packs) {
                if (!otherPack.equals(ownPack)) {
                    found.addAll(compiled.referencesTo(CONTENT + otherPack + "/"));
                }
            }
        }
        assertEquals(List.of(), found);
    }

    private static String contentPackOf(String className) {
        if (!className.startsWith(CONTENT)) {
            return null;
        }
        String rest = className.substring(CONTENT.length());
        int slash = rest.indexOf('/');
        return slash > 0 ? rest.substring(0, slash) : null;
    }

    private static List<String> violations(String fromPackage, String forbiddenPackage) throws IOException {
        List<String> found = new ArrayList<>();
        for (CompiledClass compiled : compiledClasses()) {
            if (compiled.name().startsWith(fromPackage)) {
                found.addAll(compiled.referencesTo(forbiddenPackage));
            }
        }
        return found;
    }

    private static List<CompiledClass> compiledClasses() throws IOException {
        Path root = Path.of(System.getProperty("tcmagic.mainClassesDir"));
        List<CompiledClass> classes = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
                String name = root.relativize(file).toString().replace('\\', '/');
                List<String> strings = new ArrayList<>();
                for (PoolEntry entry : ClassFile.of().parse(file).constantPool()) {
                    if (entry instanceof Utf8Entry utf8) {
                        strings.add(utf8.stringValue());
                    }
                }
                classes.add(new CompiledClass(name, strings));
            }
        }
        assertFalse(classes.isEmpty(), "no compiled classes found under " + root);
        return classes;
    }

    private record CompiledClass(String name, List<String> constantPoolStrings) {
        List<String> referencesTo(String forbiddenPackage) {
            return constantPoolStrings.stream()
                    .filter(text -> text.contains(forbiddenPackage))
                    .map(text -> name + " -> " + text)
                    .toList();
        }
    }
}
