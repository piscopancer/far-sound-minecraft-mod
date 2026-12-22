import java.io.*;
import java.nio.file.*;
import java.lang.instrument.*;
import java.lang.invoke.MethodHandles;
import java.util.*;
import com.sun.tools.attach.VirtualMachine;

public class Reload {
    public static void main(String[] args) throws Exception {
        Path dir = Path.of("run-local").toRealPath();
        var matches = new ArrayList<String>();
        for (var vm : VirtualMachine.list()) {
            if (!vm.displayName().contains("cpw.mods.bootstraplauncher.BootstrapLauncher")) continue;
            var target = VirtualMachine.attach(vm);
            try {
                if (Files.isSameFile(dir,Path.of(target.getSystemProperties().getProperty("user.dir"))))
                    matches.add(vm.id());
            } finally { target.detach(); }
        }
        if (matches.size()!=1) throw new IllegalStateException("Expected one Far Sound dev client, found "+matches.size());
        var vm = VirtualMachine.attach(matches.getFirst());
        try { vm.loadAgent(Path.of("build/reload.jar").toAbsolutePath().toString(),dir.getParent().toString()); }
        finally { vm.detach(); }
        System.out.println("Far Sound updated. Reopen the configuration screen.");
    }

    public static void agentmain(String root, Instrumentation inst) throws Exception {
        Path path = Path.of(root);
        if (!Files.isSameFile(path.resolve("run-local"),Path.of("."))) throw new IOException("Wrong game directory");
        try {
            Class<?> client = Arrays.stream(inst.getAllLoadedClasses()).filter(c->c.getName().equals("dev.farsound.Client")).findFirst().orElseThrow();
            Module ours = Reload.class.getModule();
            inst.redefineModule(Object.class.getModule(),Set.of(),Map.of(
                "jdk.internal.org.objectweb.asm",Set.of(ours),"jdk.internal.org.objectweb.asm.tree",Set.of(ours)),Map.of(),Set.of(),Map.of());
            inst.redefineModule(client.getModule(),Set.of(),Map.of(),Map.of("dev.farsound",Set.of(ours)),Set.of(),Map.of());
            var lookup = MethodHandles.privateLookupIn(client,MethodHandles.lookup());
            var cl = client.getClassLoader();
            Path classes = path.resolve("build/hot/dev/farsound");
            for (String name : List.of("Horizon","HorizonUI")) {
                try { Class.forName("dev.farsound."+name,false,cl); }
                catch (ClassNotFoundException ex) { lookup.defineClass(Files.readAllBytes(classes.resolve(name+".class"))); }
            }
            Class<?> server = Class.forName("net.minecraft.server.level.ServerLevel",false,cl);
            Class<?> engine = Class.forName("net.minecraft.client.sounds.SoundEngine",false,cl);
            var results = new HashMap<Class<?>,byte[]>();
            ClassFileTransformer capture = new ClassFileTransformer() {
                public byte[] transform(ClassLoader loader,String name,Class<?> c,java.security.ProtectionDomain pd,byte[] buf) {
                    if (c==server || c==engine) results.put(c,buf.clone());
                    return null;
                }
            };
            inst.addTransformer(capture,true);
            try { inst.retransformClasses(server,engine); } finally { inst.removeTransformer(capture); }
            inst.redefineClasses(new ClassDefinition(server,Patch.edit(results.get(server),true)),
                new ClassDefinition(engine,Patch.edit(results.get(engine),false)),
                new ClassDefinition(client,Files.readAllBytes(classes.resolve("Client.class"))));
        } catch (Throwable ex) {
            try (var out = new PrintWriter(Files.newBufferedWriter(path.resolve("build/reload-error.log")))) { ex.printStackTrace(out); }
            throw ex;
        }
    }
}
