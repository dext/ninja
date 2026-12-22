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

import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaProperties;
import org.apache.commons.fileupload.FileItemStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DiskFileItemProviderTest {
    private static final byte[] CONTENT = "receipt bytes".getBytes(StandardCharsets.UTF_8);

    @TempDir
    Path temp;

    @BeforeEach
    void posixWithPermissiveUmask() throws IOException {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        // Under a strict umask such as 077 any file comes out owner-only, so these tests could not tell
        // the fix from the old code.
        Path control = Files.createFile(temp.resolve("control"));
        assumeFalse(PosixFilePermissions.toString(Files.getPosixFilePermissions(control)).equals("rw-------"),
            "umask hides group and other permissions");
        Files.delete(control);
    }

    @Test
    void spoolFileIsOnlyAccessibleToItsOwner() throws Exception {
        FileItem fileItem = provider(temp).create(upload(new ByteArrayInputStream(CONTENT)));

        assertThat(Files.getPosixFilePermissions(fileItem.getFile().toPath()))
            .containsExactlyInAnyOrder(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
        assertThat(Files.readAllBytes(fileItem.getFile().toPath())).isEqualTo(CONTENT);
    }

    @Test
    void uploadIsWrittenIntoTheFileCreatedForIt() throws Exception {
        Path folder = temp;
        AtomicReference<Object> createdFileKey = new AtomicReference<>();
        AtomicReference<Set<PosixFilePermission>> permissionsWhileWriting = new AtomicReference<>();
        InputStream body = new FilterInputStream(new ByteArrayInputStream(CONTENT)) {
            @Override
            public int read(byte[] b, int off, int len) throws IOException {
                if (permissionsWhileWriting.get() == null) {
                    permissionsWhileWriting.set(permissions(onlyFileIn(folder)));
                }
                return super.read(b, off, len);
            }
        };
        FileItemStream item = upload(body);
        when(item.openStream()).thenAnswer(invocation -> {
            createdFileKey.set(fileKey(onlyFileIn(folder)));
            return body;
        });

        FileItem fileItem = provider(folder).create(item);

        assertThat(fileKey(fileItem.getFile().toPath())).isEqualTo(createdFileKey.get());
        assertThat(permissionsWhileWriting.get())
            .containsExactlyInAnyOrder(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
    }

    @Test
    void uploadNeverFollowsASymlinkSwappedInForTheSpoolFile() throws Exception {
        Path folder = Files.createDirectory(temp.resolve("shared"));
        Path victim = temp.resolve("app.conf");
        Files.writeString(victim, "db.password=secret");
        FileItemStream item = upload(new ByteArrayInputStream(CONTENT));
        // another account with write access to the folder replaces the spool file before the bytes arrive
        when(item.openStream()).thenAnswer(invocation -> {
            Path spool = onlyFileIn(folder);
            Files.delete(spool);
            Files.createSymbolicLink(spool, victim);
            return new ByteArrayInputStream(CONTENT);
        });

        provider(folder).create(item);

        assertThat(Files.readString(victim)).isEqualTo("db.password=secret");
    }

    @Test
    void folderThatCannotBeCreatedFailsUploadsNotStartup() throws Exception {
        Path notAFolder = Files.createFile(temp.resolve("not-a-folder"));
        DiskFileItemProvider provider = provider(notAFolder.resolve("spool"));

        assertThatThrownBy(() -> provider.create(upload(new ByteArrayInputStream(CONTENT))))
            .isInstanceOf(RuntimeException.class)
            .hasMessage("Failed to create temporary uploaded file on disk");
    }

    @Test
    void invalidFolderPathDoesNotStopStartup() {
        assertThat(provider(temp + "/bad\u0000folder")).isNotNull();
    }

    @Test
    void folderTheProviderCreatesIsOnlyAccessibleToItsOwner() throws Exception {
        Path folder = temp.resolve("uploads/spool");

        provider(folder);

        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(folder)))
            .isEqualTo("rwx------");
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(folder.getParent())))
            .isEqualTo("rwx------");
    }

    @Test
    void existingFolderKeepsItsPermissions() throws Exception {
        Path folder = Files.createDirectory(temp.resolve("shared"));
        Files.setPosixFilePermissions(folder, PosixFilePermissions.fromString("rwxr-xr-x"));

        provider(folder);

        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(folder))).isEqualTo("rwxr-xr-x");
    }

    @Test
    void cleanupDeletesTheSpoolFile() throws Exception {
        FileItem fileItem = provider(temp).create(upload(new ByteArrayInputStream(CONTENT)));

        fileItem.cleanup();

        assertThat(fileItem.getFile()).doesNotExist();
    }

    private static DiskFileItemProvider provider(Path folder) {
        return provider(folder.toString());
    }

    private static DiskFileItemProvider provider(String folder) {
        NinjaProperties ninjaProperties = mock(NinjaProperties.class);
        when(ninjaProperties.get(NinjaConstant.UPLOADS_TEMP_FOLDER)).thenReturn(folder);
        return new DiskFileItemProvider(ninjaProperties);
    }

    private static FileItemStream upload(InputStream body) throws IOException {
        FileItemStream item = mock(FileItemStream.class);
        when(item.getName()).thenReturn("receipt.pdf");
        when(item.getContentType()).thenReturn("application/pdf");
        when(item.openStream()).thenReturn(body);
        return item;
    }

    private static Path onlyFileIn(Path folder) {
        try (Stream<Path> files = Files.list(folder)) {
            List<Path> all = files.toList();
            assertThat(all).hasSize(1);
            return all.get(0);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static Object fileKey(Path file) {
        try {
            return Files.readAttributes(file, BasicFileAttributes.class).fileKey();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static Set<PosixFilePermission> permissions(Path file) {
        try {
            return Files.getPosixFilePermissions(file);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
