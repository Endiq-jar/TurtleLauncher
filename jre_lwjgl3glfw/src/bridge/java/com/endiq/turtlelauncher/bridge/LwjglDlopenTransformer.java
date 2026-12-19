package com.endiq.turtlelauncher.bridge;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;

/**
 * Pure Java-8 constant-pool / method-body rewriter for {@code org/lwjgl/system/linux/DynamicLinkLoader}.
 *
 * <p>On Android, LWJGL's stock {@code DynamicLinkLoader.ndlopen} inside {@code liblwjgl.so}
 * is a 16-byte tail-call thunk to {@code dlopen()}. Because of the tail call, bionic sees
 * the JVM's generated native-wrapper stub as the return address, classifies the caller as
 * belonging to no loaded ELF, and opens {@code libSDL3.so} / Vulkan shaderc inside bionic's
 * anonymous linker namespace instead of the app classloader namespace where the ART side
 * already loaded and initialized {@code libSDL3.so}.
 *
 * <p>Historically {@code SdlMainReadyBootstrap} worked around this by calling
 * {@code System.loadLibrary("pojavexec")} on the guest system classloader so {@code libpojavexec}'s
 * {@code JNI_OnLoad} would re-register {@code DynamicLinkLoader.ndlopen}. That broke every
 * mod-loader launch (Fabric/Quilt Knot, Forge/NeoForge) in two ways:
 * <ol>
 *   <li>Loading {@code libpojavexec} or touching {@code DynamicLinkLoader} on the system
 *       classloader binds {@code libpojavexec.so} / {@code liblwjgl.so} to {@code app}, so
 *       {@code knot//org.lwjgl.system.Library.loadSystem} fails with
 *       {@code UnsatisfiedLinkError: Native Library ... already loaded in another classloader}
 *       (masked by LWJGL as {@code Failed to locate library: liblwjgl.so}).</li>
 *   <li>{@code libpojavexec.so}'s guest {@code JNI_OnLoad} unconditionally looks up
 *       {@code org/lwjgl/glfw/GLFW} without null checks, which is absent in child classloaders
 *       for SDL-based Minecraft 26.3+.</li>
 * </ol>
 *
 * <p>Registering this transformer via {@code -javaagent:turtle-filedialogs.jar} rewrites
 * {@code DynamicLinkLoader.dlopen(ByteBuffer, int)} and {@code dlopen(CharSequence, int)}
 * in EVERY classloader (system, Knot, Modular, Launchwrapper) at class-load time so its
 * {@code invokestatic ndlopen(JI)J} call instead targets
 * {@link GameFileDialogs#dlopenBridge(long, int)} on the system classloader, backed by
 * {@code libturtlefiledialogs.so} in the Android app classloader namespace.
 */
final class LwjglDlopenTransformer implements ClassFileTransformer {
    static final String TARGET_INTERNAL_NAME = "org/lwjgl/system/linux/DynamicLinkLoader";
    private static final String BRIDGE_OWNER = "com/endiq/turtlelauncher/bridge/GameFileDialogs";
    private static final String BRIDGE_METHOD = "dlopenBridge";
    private static final String BRIDGE_DESC = "(JI)J";

    @Override
    public byte[] transform(
            ClassLoader loader,
            String className,
            Class<?> classBeingRedefined,
            ProtectionDomain protectionDomain,
            byte[] classfileBuffer) {
        if (!TARGET_INTERNAL_NAME.equals(className) || classfileBuffer == null) {
            return null;
        }
        try {
            return rewriteDynamicLinkLoader(classfileBuffer);
        } catch (Throwable t) {
            System.err.println("TurtleSDL3: failed to transform DynamicLinkLoader in loader "
                + loader + ": " + t);
            return null;
        }
    }

    static byte[] rewriteDynamicLinkLoader(byte[] data) {
        if (data.length < 24 || readU4(data, 0) != 0xCAFEBABE) {
            return null;
        }
        int cpCount = readU2(data, 8);
        int[] tags = new int[cpCount + 8];
        int[] refA = new int[cpCount + 8];
        int[] refB = new int[cpCount + 8];
        String[] utf8 = new String[cpCount + 8];

        int pos = 10;
        int idx = 1;
        while (idx < cpCount) {
            int tag = data[pos++] & 0xFF;
            tags[idx] = tag;
            switch (tag) {
                case 1: { // CONSTANT_Utf8
                    int len = readU2(data, pos);
                    pos += 2;
                    utf8[idx] = decodeModifiedUtf8(data, pos, len);
                    pos += len;
                    break;
                }
                case 3: // Integer
                case 4: // Float
                case 17: // Dynamic
                case 18: // InvokeDynamic
                    pos += 4;
                    break;
                case 5: // Long
                case 6: // Double
                    pos += 8;
                    idx++;
                    break;
                case 7: // Class
                case 8: // String
                case 16: // MethodType
                case 19: // Module
                case 20: // Package
                    refA[idx] = readU2(data, pos);
                    pos += 2;
                    break;
                case 9: // Fieldref
                case 10: // Methodref
                case 11: // InterfaceMethodref
                case 12: // NameAndType
                    refA[idx] = readU2(data, pos);
                    refB[idx] = readU2(data, pos + 2);
                    pos += 4;
                    break;
                case 15: // MethodHandle
                    pos += 3;
                    break;
                default:
                    return null;
            }
            idx++;
        }
        int cpEnd = pos;

        // Locate the existing CONSTANT_Methodref for DynamicLinkLoader.ndlopen:(JI)J.
        int ndlopenMethodRef = -1;
        for (int i = 1; i < cpCount; i++) {
            if (tags[i] == 10) {
                int clsIdx = refA[i];
                int natIdx = refB[i];
                if (clsIdx > 0 && clsIdx < cpCount && tags[clsIdx] == 7
                        && natIdx > 0 && natIdx < cpCount && tags[natIdx] == 12) {
                    String owner = utf8[refA[clsIdx]];
                    String name = utf8[refA[natIdx]];
                    String desc = utf8[refB[natIdx]];
                    if (TARGET_INTERNAL_NAME.equals(owner)
                            && "ndlopen".equals(name)
                            && BRIDGE_DESC.equals(desc)) {
                        ndlopenMethodRef = i;
                        break;
                    }
                }
            }
        }
        if (ndlopenMethodRef < 0) {
            return null;
        }

        // Append constant-pool entries for GameFileDialogs.dlopenBridge:(JI)J:
        //   cpCount + 0: Utf8 "com/endiq/turtlelauncher/bridge/GameFileDialogs"
        //   cpCount + 1: Class #(cpCount + 0)
        //   cpCount + 2: Utf8 "dlopenBridge"
        //   cpCount + 3: Utf8 "(JI)J"
        //   cpCount + 4: NameAndType #(cpCount + 2) #(cpCount + 3)
        //   cpCount + 5: Methodref #(cpCount + 1) #(cpCount + 4)
        if (cpCount + 6 >= 65535) {
            return null;
        }
        byte[] ownerBytes = encodeAscii(BRIDGE_OWNER);
        byte[] methodBytes = encodeAscii(BRIDGE_METHOD);
        byte[] descBytes = encodeAscii(BRIDGE_DESC);

        int ownerUtfIdx = cpCount;
        int ownerClsIdx = cpCount + 1;
        int nameUtfIdx = cpCount + 2;
        int descUtfIdx = cpCount + 3;
        int natIdx = cpCount + 4;
        int bridgeMethodRef = cpCount + 5;
        int newCpCount = cpCount + 6;

        int extraLen = (3 + ownerBytes.length)
            + 3
            + (3 + methodBytes.length)
            + (3 + descBytes.length)
            + 5
            + 5;
        byte[] out = new byte[data.length + extraLen];
        System.arraycopy(data, 0, out, 0, 8);
        writeU2(out, 8, newCpCount);
        System.arraycopy(data, 10, out, 10, cpEnd - 10);

        int w = cpEnd;
        w = writeUtf8Entry(out, w, ownerBytes);
        out[w++] = 7;
        writeU2(out, w, ownerUtfIdx);
        w += 2;
        w = writeUtf8Entry(out, w, methodBytes);
        w = writeUtf8Entry(out, w, descBytes);
        out[w++] = 12;
        writeU2(out, w, nameUtfIdx);
        writeU2(out, w + 2, descUtfIdx);
        w += 4;
        out[w++] = 10;
        writeU2(out, w, ownerClsIdx);
        writeU2(out, w + 2, natIdx);
        w += 4;

        int tailLen = data.length - cpEnd;
        System.arraycopy(data, cpEnd, out, w, tailLen);

        // Walk fields and methods in `out` (starting at w) and rewrite `invokestatic #ndlopenMethodRef`
        // inside `dlopen(...)` methods to `invokestatic #bridgeMethodRef`. Stacks and frames are identical
        // because `(JI)J -> (JI)J` is an exact descriptor match.
        int cursor = w + 6; // access_flags, this_class, super_class
        int interfacesCount = readU2(out, cursor);
        cursor += 2 + interfacesCount * 2;
        int fieldsCount = readU2(out, cursor);
        cursor += 2;
        for (int f = 0; f < fieldsCount; f++) {
            cursor += 6;
            int attrCount = readU2(out, cursor);
            cursor += 2;
            for (int a = 0; a < attrCount; a++) {
                int attrLen = readU4(out, cursor + 2);
                cursor += 6 + attrLen;
            }
        }
        int methodsCount = readU2(out, cursor);
        cursor += 2;
        int patchedCalls = 0;
        for (int m = 0; m < methodsCount; m++) {
            int nameIdx = readU2(out, cursor + 2);
            String mName = nameIdx > 0 && nameIdx < cpCount ? utf8[nameIdx] : "";
            cursor += 6;
            int attrCount = readU2(out, cursor);
            cursor += 2;
            for (int a = 0; a < attrCount; a++) {
                int attrNameIdx = readU2(out, cursor);
                int attrLen = readU4(out, cursor + 2);
                String attrName = attrNameIdx > 0 && attrNameIdx < cpCount ? utf8[attrNameIdx] : "";
                if ("dlopen".equals(mName) && "Code".equals(attrName)) {
                    int codeStart = cursor + 6 + 8; // max_stack(2) + max_locals(2) + code_length(4)
                    int codeLen = readU4(out, cursor + 6 + 4);
                    patchedCalls += patchInvokestatic(out, codeStart, codeLen, ndlopenMethodRef, bridgeMethodRef);
                }
                cursor += 6 + attrLen;
            }
        }
        return patchedCalls > 0 ? out : null;
    }

    private static int patchInvokestatic(byte[] code, int start, int length, int oldRef, int newRef) {
        int end = start + length;
        int pc = start;
        int patched = 0;
        while (pc < end) {
            int opcode = code[pc] & 0xFF;
            if (opcode == 0xB8 && pc + 2 < end) { // invokestatic
                int target = readU2(code, pc + 1);
                if (target == oldRef) {
                    writeU2(code, pc + 1, newRef);
                    patched++;
                }
                pc += 3;
                continue;
            }
            int step = instructionLength(code, start, pc, opcode);
            if (step <= 0) break;
            pc += step;
        }
        return patched;
    }

    private static int instructionLength(byte[] code, int codeStart, int pc, int opcode) {
        switch (opcode) {
            case 0xAA: { // tableswitch
                int rel = pc - codeStart;
                int pad = (4 - ((rel + 1) & 3)) & 3;
                int base = pc + 1 + pad;
                int low = readU4(code, base + 4);
                int high = readU4(code, base + 8);
                return 1 + pad + 12 + (high - low + 1) * 4;
            }
            case 0xAB: { // lookupswitch
                int rel = pc - codeStart;
                int pad = (4 - ((rel + 1) & 3)) & 3;
                int base = pc + 1 + pad;
                int npairs = readU4(code, base + 4);
                return 1 + pad + 8 + npairs * 8;
            }
            case 0xC4: { // wide
                int sub = code[pc + 1] & 0xFF;
                return sub == 0x84 ? 6 : 4;
            }
            case 0x10: case 0x12: case 0x15: case 0x16: case 0x17: case 0x18: case 0x19:
            case 0x36: case 0x37: case 0x38: case 0x39: case 0x3A: case 0xA9: case 0xBC:
                return 2;
            case 0x11: case 0x13: case 0x14: case 0x84:
            case 0x99: case 0x9A: case 0x9B: case 0x9C: case 0x9D: case 0x9E: case 0x9F:
            case 0xA0: case 0xA1: case 0xA2: case 0xA3: case 0xA4: case 0xA5: case 0xA6:
            case 0xA7: case 0xA8: case 0xB2: case 0xB3: case 0xB4: case 0xB5: case 0xB6:
            case 0xB7: case 0xB8: case 0xBB: case 0xBD: case 0xC0: case 0xC1: case 0xC6:
            case 0xC7:
                return 3;
            case 0xC5:
                return 4;
            case 0xB9: case 0xBA: case 0xC8: case 0xC9:
                return 5;
            default:
                return 1;
        }
    }

    private static int readU2(byte[] b, int off) {
        return ((b[off] & 0xFF) << 8) | (b[off + 1] & 0xFF);
    }

    private static int readU4(byte[] b, int off) {
        return ((b[off] & 0xFF) << 24)
            | ((b[off + 1] & 0xFF) << 16)
            | ((b[off + 2] & 0xFF) << 8)
            | (b[off + 3] & 0xFF);
    }

    private static void writeU2(byte[] b, int off, int val) {
        b[off] = (byte) ((val >>> 8) & 0xFF);
        b[off + 1] = (byte) (val & 0xFF);
    }

    private static int writeUtf8Entry(byte[] out, int off, byte[] utf) {
        out[off++] = 1;
        writeU2(out, off, utf.length);
        off += 2;
        System.arraycopy(utf, 0, out, off, utf.length);
        return off + utf.length;
    }

    private static byte[] encodeAscii(String s) {
        byte[] b = new byte[s.length()];
        for (int i = 0; i < s.length(); i++) {
            b[i] = (byte) s.charAt(i);
        }
        return b;
    }

    private static String decodeModifiedUtf8(byte[] b, int off, int len) {
        char[] chars = new char[len];
        int n = 0;
        int end = off + len;
        for (int i = off; i < end; i++) {
            chars[n++] = (char) (b[i] & 0xFF);
        }
        return new String(chars, 0, n);
    }
}
