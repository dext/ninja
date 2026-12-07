/**
 * Copyright (C) the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package ninja.uploads;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.channels.Channels;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.EnumSet;
import java.util.Set;

import ninja.utils.NinjaConstant;
import ninja.utils.NinjaProperties;

import org.apache.commons.fileupload.FileItemHeaders;
import org.apache.commons.fileupload.FileItemStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.inject.Inject;
import com.google.inject.Singleton;

/**
 * {@link FileItemProvider} that save uploaded files on disk, in a temporary folder.
 * The default folder location is specified by the system property "java.io.tmpdir",
 * and can be changed using "uploads.temp_folder" ninja property.
 * <br><br>
 * Temporary files are automatically deleted at the end or the request.
 * <br><br>
 * On POSIX file systems each temporary file is readable and writable by its owner
 * only, and a folder this provider has to create is accessible to its owner only.
 * An existing folder keeps its permissions.
 * 
 * @author Christian Bourgeois
 *
 */
@Singleton
public class DiskFileItemProvider implements FileItemProvider {

    private static final Logger logger = LoggerFactory.getLogger(DiskFileItemProvider.class);

    private static final SecureRandom random = new SecureRandom();

    private static final Set<StandardOpenOption> CREATE_NEW_FOR_WRITING =
        EnumSet.of(StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);

    private final boolean posix = FileSystems.getDefault().supportedFileAttributeViews().contains("posix");

    private File tmpFolder;

    @Inject
    public DiskFileItemProvider(NinjaProperties ninjaProperties) {
        String tempName = ninjaProperties.get(NinjaConstant.UPLOADS_TEMP_FOLDER);
        if (tempName == null) {
            tempName = System.getProperty("java.io.tmpdir");
        }
        this.tmpFolder = new File(tempName);
        if (!tmpFolder.exists()) {
            try {
                Files.createDirectories(tmpFolder.toPath(), ownerOnly("rwx------"));
            } catch (IOException | InvalidPathException e) {
                // Guice creates this singleton eagerly in prod, so throwing would stop applications that never
                // upload. Each upload fails with its own error instead.
                logger.warn("Failed to create uploads temp folder {}", tmpFolder, e);
            }
        }
    }
    
    @Override
    public FileItem create(FileItemStream item) {
        
        // Read before the temp file exists: getName() throws for a file name with a NUL character.
        final String name = item.getName();
        final String contentType = item.getContentType();
        final FileItemHeaders headers = item.getHeaders();

        final SpoolFile spool;
        try {
            spool = createSpoolFile();
        } catch (IOException e) {
            throw new RuntimeException("Failed to create temporary uploaded file on disk", e);
        }
        final File file = spool.file();

        // The caller never gets a FileItem when the copy fails, so nobody else can delete the file.
        boolean copied = false;
        try {
            try (OutputStream os = spool.out(); InputStream is = item.openStream()) {
                is.transferTo(os);
            }
            copied = true;
        } catch (IOException e) {
            throw new RuntimeException("Failed to create temporary uploaded file on disk", e);
        } finally {
            if (!copied) {
                file.delete();
            }
        }

        return new FileItem() {
            @Override
            public String getFileName() {
                return name;
            }
            @Override
            public InputStream getInputStream() {
                try {
                    return new FileInputStream(file);
                } catch (FileNotFoundException e) {
                    throw new RuntimeException("Failed to read temporary uploaded file from disk", e);
                }
            }
            @Override
            public File getFile() {
                return file;
            }
            @Override
            public String getContentType() {
                return contentType;
            }
            @Override
            public FileItemHeaders getHeaders() {
                return headers;
            }
            @Override
            public void cleanup() {
                // try to delete temporary file, silently fail on error
                try {
                    file.delete();
                } catch (Exception e) {
                }
            }
        };

    }

    private record SpoolFile(File file, OutputStream out) {}

    /**
     * Creates and opens the file in one exclusive call. Opening the path a second time would follow
     * whatever another account with write access to the folder put there in the meantime, a symlink
     * included.
     */
    private SpoolFile createSpoolFile() throws IOException {
        while (true) {
            Path path = tmpFolder.toPath().resolve("nju" + Long.toUnsignedString(random.nextLong()) + ".tmp");
            try {
                OutputStream out = Channels.newOutputStream(
                    Files.newByteChannel(path, CREATE_NEW_FOR_WRITING, ownerOnly("rw-------")));
                return new SpoolFile(path.toFile(), out);
            } catch (FileAlreadyExistsException e) {
                // name taken, draw another
            }
        }
    }

    private FileAttribute<?>[] ownerOnly(String permissions) {
        return posix
            ? new FileAttribute<?>[] {PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString(permissions))}
            : new FileAttribute<?>[0];
    }

}
