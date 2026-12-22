import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

class Patch {
    static byte[] edit(byte[] bytes,boolean server) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node,0);
        int changes = 0;
        for (MethodNode m : node.methods) {
            if (server && m.name.contains("farSound$blast")) {
                m.instructions.clear();
                m.localVariables = null;
                m.tryCatchBlocks.clear();
                m.visibleLocalVariableAnnotations=null;
                m.invisibleLocalVariableAnnotations=null;
                m.visitVarInsn(ALOAD,0);
                m.visitVarInsn(DLOAD,4);
                m.visitVarInsn(DLOAD,6);
                m.visitVarInsn(DLOAD,8);
                m.visitVarInsn(ALOAD,15);
                m.visitMethodInsn(INVOKESTATIC,"dev/farsound/Horizon","blast","(Lnet/minecraft/server/level/ServerLevel;DDDLnet/minecraft/core/Holder;)V",false);
                m.visitInsn(RETURN);
                changes++;
            } else if (!server && m.name.contains("farSound$update")) {
                for (var i : m.instructions.toArray()) if (i instanceof MethodInsnNode call && call.name.equals("fade")) {
                    m.instructions.insertBefore(i,new VarInsnNode(ALOAD,1));
                    m.instructions.insertBefore(i,new MethodInsnNode(INVOKESTATIC,"dev/farsound/HorizonUI","range","(DLnet/minecraft/client/resources/sounds/SoundInstance;)D",false));
                    changes++;
                }
            }
        }
        if (changes!=1) throw new IllegalStateException("Unexpected Far Sound version: "+node.name+" matched "+changes);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
