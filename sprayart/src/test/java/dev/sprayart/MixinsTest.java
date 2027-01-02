package dev.sprayart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Each mixin has what it goes into in this version of the game. In a player's game one whose target is gone does
 * nothing, and says nothing.
 */
final class MixinsTest {
    private static final String CALLBACK = "org/spongepowered/asm/mixin/injection/callback/CallbackInfo";

    @Test
    void theirTargetsAreThere() throws IOException {
        JsonObject config;
        try (InputStream file = open("sprayart.mixins.json")) {
            config = JsonParser.parseReader(new InputStreamReader(file, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        String folder = config.get("package").getAsString().replace('.', '/') + "/";
        int checked = 0;
        for (String list : List.of("mixins", "client")) {
            for (var name : config.getAsJsonArray(list)) {
                checked += check(read(folder + name.getAsString().replace('.', '/')));
            }
        }
        assertTrue(checked >= 5, "only " + checked + " were found");
    }

    /** How many of its methods go into others. */
    private static int check(ClassNode mixin) throws IOException {
        AnnotationNode into = mixin.invisibleAnnotations.stream().filter(each -> each.desc.endsWith("/Mixin;"))
            .findFirst().orElseThrow();
        if (mixin.invisibleAnnotations.stream().anyMatch(each -> each.desc.endsWith("/Pseudo;"))) {
            // It goes into another mod, which is not there now. The GameTests with that mod tell.
            return 0;
        }
        List<Type> targets = value(into, "value");
        int checked = 0;
        for (Type type : targets) {
            ClassNode target = read(type.getInternalName());
            for (MethodNode method : mixin.methods) {
                checked += check(mixin.name, method, target);
            }
        }
        return checked;
    }

    private static int check(String mixin, MethodNode method, ClassNode target) {
        int checked = 0;
        for (AnnotationNode each : method.visibleAnnotations == null ? List.<AnnotationNode>of()
            : method.visibleAnnotations) {
            String where = mixin + "." + method.name + " into " + target.name;
            if (each.desc.endsWith("/Accessor;")) {
                String field = value(each, "value");
                assertTrue(target.fields.stream().anyMatch(at -> at.name.equals(field)), where);
                checked++;
            } else if (each.desc.endsWith("/Inject;")) {
                List<String> names = value(each, "method");
                assertEquals(names.size(), names.stream().filter(name -> fits(method, name, target)).count(), where);
                checked++;
            }
        }
        return checked;
    }

    /** Whether the target has a method of that name whose arguments the injected one takes, all of them or none. */
    private static boolean fits(MethodNode injected, String name, ClassNode target) {
        List<Type> takes = Stream.of(Type.getArgumentTypes(injected.desc))
            .takeWhile(type -> !type.getInternalName().startsWith(CALLBACK)).toList();
        return target.methods.stream().filter(at -> name.equals(at.name) || name.equals(at.name + at.desc))
            .anyMatch(at -> takes.isEmpty() || takes.equals(Arrays.asList(Type.getArgumentTypes(at.desc))));
    }

    @SuppressWarnings("unchecked")
    private static <T> T value(AnnotationNode of, String name) {
        return (T) of.values.get(of.values.indexOf(name) + 1);
    }

    private static ClassNode read(String name) throws IOException {
        try (InputStream file = open(name + ".class")) {
            ClassNode read = new ClassNode();
            new ClassReader(file).accept(read, ClassReader.SKIP_CODE);
            return read;
        }
    }

    private static InputStream open(String file) {
        InputStream found = MixinsTest.class.getClassLoader().getResourceAsStream(file);
        assertTrue(found != null, "there is no " + file);
        return found;
    }
}
