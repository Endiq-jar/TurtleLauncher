package net.endiq.launcher.tasks;

import com.endiq.turtlelauncher.utils.path.PathManager;

import net.endiq.launcher.Architecture;
import net.endiq.launcher.utils.FileUtils;

import java.io.File;
import java.io.FileInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Locale;
import java.util.UUID;
import java.util.zip.CRC32;
import java.util.zip.ZipFile;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class NativesExtractor {
    private static final ArrayList<String> LIBRARY_BLACKLIST = createLibraryBlacklist();
    private final File mDestinationDir;
    private final String mLibraryLocation;

    public NativesExtractor(File mDestinationDir) {
        this.mDestinationDir = mDestinationDir;
        this.mLibraryLocation = "jni/"+getAarArchitectureName()+"/";
    }

    private static ArrayList<String> createLibraryBlacklist() {
        String nativeLibPath = PathManager.DIR_NATIVE_LIB;
        String[] includedLibraryNames = nativeLibPath == null ? null : new File(nativeLibPath).list();
        if (includedLibraryNames == null) includedLibraryNames = new String[0];
        ArrayList<String> blacklist = new ArrayList<>(includedLibraryNames.length);
        for(String libraryName : includedLibraryNames) {
            // allow overriding jnidispatch (as the integrated version may be too old)
            if(libraryName.equals("libjnidispatch.so")) continue;
            blacklist.add(libraryName);
        }
        blacklist.trimToSize();
        return blacklist;
    }

    private static String getAarArchitectureName() {
        int architecture = Architecture.getProcessArchitecture();
        switch (architecture) {
            case Architecture.ARCH_ARM:
                return "armeabi-v7a";
            case Architecture.ARCH_ARM64:
                return "arm64-v8a";
            case Architecture.ARCH_X86:
                return "x86";
            case Architecture.ARCH_X86_64:
                return "x86_64";
        }
        throw new RuntimeException("Unknown CPU architecture: "+architecture);
    }

    /** Validate ZIP structure and require at least one native for the running Android ABI. */
    public static boolean isValidAarForDevice(File source) {
        if (source == null || !source.isFile() || source.length() < 22L) return false;
        String nativePrefix;
        try {
            nativePrefix = "jni/" + getAarArchitectureName() + "/";
        } catch (RuntimeException unsupportedAbi) {
            return false;
        }
        try (ZipFile zip = new ZipFile(source)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (!entry.isDirectory() && entry.getName().startsWith(nativePrefix)
                        && entry.getName().endsWith(".so") && entry.getSize() > 0L) return true;
            }
        } catch (IOException invalidArchive) {
            return false;
        }
        return false;
    }

    public void extractFromAar(File source) throws IOException {
        if (source == null || !source.getName().toLowerCase(Locale.ROOT).endsWith(".aar")) {
            throw new IOException("Expected an Android AAR native archive, got " + source);
        }
        if (!isValidAarForDevice(source)) {
            throw new IOException("Invalid or incomplete Android native archive for ABI " + getAarArchitectureName() + ": " + source);
        }
        byte[] buffer = new byte[8192];
        try (FileInputStream fileInputStream = new FileInputStream(source);
             ZipInputStream zipInputStream = new ZipInputStream(fileInputStream)) {
            // Wrap the ZIP input stream into a non-closeable stream to
            // avoid it being closed by processEntry()
            NonCloseableInputStream entryCopyStream = new NonCloseableInputStream(zipInputStream);
            ZipEntry entry;
            while((entry = zipInputStream.getNextEntry()) != null) {
                String entryName = entry.getName();
                if(!entryName.startsWith(mLibraryLocation) || entry.isDirectory()) continue;
                // Entry name is actually the full path, so we need to strip the path before extraction
                entryName = FileUtils.getFileName(entryName);
                // getFileName may make the file name null, avoid that case.
                if(entryName == null || LIBRARY_BLACKLIST.contains(entryName)) continue;

                processEntry(entryCopyStream, entry, new File(mDestinationDir, entryName), buffer);
            }
        }
    }

    private static long fileCrc32(File target, byte[] buffer) throws IOException {
        try(FileInputStream fileInputStream = new FileInputStream(target)) {
            CRC32 crc32 = new CRC32();
            int len;
            while((len = fileInputStream.read(buffer)) != -1) {
                crc32.update(buffer, 0, len);
            }
            return crc32.getValue();
        }
    }

    private void processEntry(InputStream sourceStream, ZipEntry zipEntry, File entryDestination, byte[] buffer) throws IOException {
        if(entryDestination.exists()) {
            long expectedSize = zipEntry.getSize();
            long expectedCrc32 = zipEntry.getCrc();
            long realSize = entryDestination.length();
            long realCrc32 = fileCrc32(entryDestination, buffer);
            // File in archive is the same as the local one, don't extract
            if(realSize == expectedSize && realCrc32 == expectedCrc32) return;
        }
        File parent = entryDestination.getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
            throw new IOException("Cannot create native extraction directory for " + entryDestination);
        }
        File temporary = new File(parent, entryDestination.getName() + ".part-" + UUID.randomUUID());
        try {
            // Write and close a sibling temporary first so a process death cannot leave a
            // truncated .so that appears valid on the next launch.
            org.apache.commons.io.FileUtils.copyInputStreamToFile(sourceStream, temporary);
            try {
                Files.move(temporary.toPath(), entryDestination.toPath(),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temporary.toPath(), entryDestination.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            if (temporary.exists() && !temporary.delete()) temporary.deleteOnExit();
        }
    }


    private static class NonCloseableInputStream extends FilterInputStream {

        protected NonCloseableInputStream(InputStream in) {
            super(in);
        }

        @Override
        public void close() {
            // Do nothing (the point of this class)
        }
    }
}
