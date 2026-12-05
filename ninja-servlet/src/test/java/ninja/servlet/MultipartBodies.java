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

package ninja.servlet;

import java.io.ByteArrayInputStream;
import java.util.concurrent.atomic.AtomicLong;

import javax.servlet.ReadListener;
import javax.servlet.ServletInputStream;

/**
 * Builds raw multipart/form-data bodies for tests that parse them with the real Commons FileUpload.
 */
final class MultipartBodies {
    static final String BOUNDARY = "----NinjaBoundary";

    static final String CONTENT_TYPE = "multipart/form-data; boundary=" + BOUNDARY;

    private MultipartBodies() {
    }

    static String formPart(String name, String value) {
        return "--" + BOUNDARY + "\r\n"
                + "Content-Disposition: form-data; name=\"" + name + "\"\r\n"
                + "\r\n"
                + value + "\r\n";
    }

    static String filePart(String name, String fileName, String content) {
        return filePartHeader(name, fileName) + content + "\r\n";
    }

    /**
     * The start of a file part, up to where its content begins.
     */
    static String filePartHeader(String name, String fileName) {
        return "--" + BOUNDARY + "\r\n"
                + "Content-Disposition: form-data; name=\"" + name + "\"; filename=\"" + fileName + "\"\r\n"
                + "Content-Type: text/plain\r\n"
                + "\r\n";
    }

    static String closing() {
        return "--" + BOUNDARY + "--\r\n";
    }

    /**
     * Serves the bytes and adds every byte read to {@code bytesRead}.
     */
    static ServletInputStream servletInputStream(byte[] bytes, AtomicLong bytesRead) {
        ByteArrayInputStream in = new ByteArrayInputStream(bytes);
        return new ServletInputStream() {
            @Override
            public boolean isFinished() {
                return in.available() == 0;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setReadListener(ReadListener readListener) {
            }

            @Override
            public int read() {
                int b = in.read();
                if (b >= 0) {
                    bytesRead.incrementAndGet();
                }
                return b;
            }

            @Override
            public int read(byte[] b, int off, int len) {
                int n = in.read(b, off, len);
                if (n > 0) {
                    bytesRead.addAndGet(n);
                }
                return n;
            }
        };
    }
}
