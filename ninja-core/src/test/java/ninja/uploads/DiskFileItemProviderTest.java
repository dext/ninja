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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.Assume.assumeTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.File;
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
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class DiskFileItemProviderTest {

    private static final byte[] CONTENT = "receipt bytes".getBytes(StandardCharsets.UTF_8);

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    @Before
    public void posixWithPermissiveUmask() throws IOException {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        // Under a strict umask such as 077 any file comes out owner-only, so these tests could not tell
        // the fix from the old code.
        File control = temp.newFile("control");
        assumeTrue("umask hides group and other permissions",
            !PosixFilePermissions.toString(Files.getPosixFilePermissions(control.toPath())).equals("rw-------"));
        Files.delete(control.toPath());
    }

    @Test
    public void spoolFileIsOnlyAccessibleToItsOwner() throws Exception {
        FileItem fileItem = provider(temp.getRoot()).create(upload(new ByteArrayInputStream(CONTENT)));

        assertThat(Files.getPosixFilePermissions(fileItem.getFile().toPath()))
            .containsExactlyInAnyOrder(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
        assertThat(Files.readAllBytes(fileItem.getFile().toPath())).isEqualTo(CONTENT);
    }

    @Test
    public void uploadIsWrittenIntoTheFileCreatedForIt() throws Exception {
        Path folder = temp.getRoot().toPath();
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

        FileItem fileItem = provider(folder.toFile()).create(item);

        assertThat(fileKey(fileItem.getFile().toPath())).isEqualTo(createdFileKey.get());
        assertThat(permissionsWhileWriting.get())
            .containsExactlyInAnyOrder(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
    }

    @Test
    public void uploadNeverFollowsASymlinkSwappedInForTheSpoolFile() throws Exception {
        Path folder = temp.newFolder("shared").toPath();
        Path victim = temp.newFile("app.conf").toPath();
        Files.writeString(victim, "db.password=secret");
        FileItemStream item = upload(new ByteArrayInputStream(CONTENT));
        // another account with write access to the folder replaces the spool file before the bytes arrive
        when(item.openStream()).thenAnswer(invocation -> {
            Path spool = onlyFileIn(folder);
            Files.delete(spool);
            Files.createSymbolicLink(spool, victim);
            return new ByteArrayInputStream(CONTENT);
        });

        provider(folder.toFile()).create(item);

        assertThat(Files.readString(victim)).isEqualTo("db.password=secret");
    }

    @Test
    public void folderThatCannotBeCreatedFailsUploadsNotStartup() throws Exception {
        File notAFolder = temp.newFile("not-a-folder");
        DiskFileItemProvider provider = provider(new File(notAFolder, "spool"));

        assertThatThrownBy(() -> provider.create(upload(new ByteArrayInputStream(CONTENT))))
            .isInstanceOf(RuntimeException.class)
            .hasMessage("Failed to create temporary uploaded file on disk");
    }

    @Test
    public void invalidFolderPathDoesNotStopStartup() {
        File folder = new File(temp.getRoot(), "bad\u0000folder");

        DiskFileItemProvider provider = provider(folder);

        assertThat(provider).isNotNull();
    }

    @Test
    public void folderTheProviderCreatesIsOnlyAccessibleToItsOwner() throws Exception {
        File folder = new File(temp.getRoot(), "uploads/spool");

        provider(folder);

        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(folder.toPath())))
            .isEqualTo("rwx------");
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(folder.getParentFile().toPath())))
            .isEqualTo("rwx------");
    }

    @Test
    public void existingFolderKeepsItsPermissions() throws Exception {
        Path folder = temp.newFolder("shared").toPath();
        Files.setPosixFilePermissions(folder, PosixFilePermissions.fromString("rwxr-xr-x"));

        provider(folder.toFile());

        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(folder))).isEqualTo("rwxr-xr-x");
    }

    @Test
    public void cleanupDeletesTheSpoolFile() throws Exception {
        FileItem fileItem = provider(temp.getRoot()).create(upload(new ByteArrayInputStream(CONTENT)));

        fileItem.cleanup();

        assertThat(fileItem.getFile()).doesNotExist();
    }

    private static DiskFileItemProvider provider(File folder) {
        NinjaProperties ninjaProperties = mock(NinjaProperties.class);
        when(ninjaProperties.get(NinjaConstant.UPLOADS_TEMP_FOLDER)).thenReturn(folder.getAbsolutePath());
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
