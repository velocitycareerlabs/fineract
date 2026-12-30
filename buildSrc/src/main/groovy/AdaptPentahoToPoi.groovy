/**
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements. See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.SimpleRemapper

/**
 * Rewrites the calls Pentaho's Excel export makes to POI 3 methods that POI 5 no longer has. A call whose return type
 * is unchanged gets the new name. The others go to static methods of PentahoPoiCompat in fineract-provider.
 */
@CacheableTask
abstract class AdaptPentahoToPoi extends DefaultTask {

    static final String COMPAT = 'org/apache/fineract/infrastructure/report/poi/PentahoPoiCompat'
    static final String USERMODEL = 'org/apache/poi/ss/usermodel/'
    static final String XSSF_COLOR = 'org/apache/poi/xssf/usermodel/XSSFColor'

    static final Map<String, String> COLORS = [AUTOMATIC: 'Automatic', BLACK: 'Black', TAN: 'Tan'].collectEntries { poi, compat ->
        [("org/apache/poi/hssf/util/HSSFColor\$$poi".toString()): "$COMPAT\$$compat".toString()]
    }

    /** Name and descriptor of each removed method, with the POI type PentahoPoiCompat takes as its first argument */
    static final Map<String, String> REDIRECTS = [
        'getNumberOfFonts()S': 'Workbook',
        ("getFontAt(S)L${USERMODEL}Font;".toString()): 'Workbook',
        'getFontIndex()S': 'CellStyle',
        'getIndex()S': 'Font',
        'setCellType(I)V': 'Cell'
    ]

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    abstract RegularFileProperty getInputJar()

    @OutputFile
    abstract RegularFileProperty getOutputJar()

    @TaskAction
    void adapt() {
        int adapted = 0
        new ZipFile(inputJar.get().asFile).withCloseable { jar ->
            new ZipOutputStream(outputJar.get().asFile.newOutputStream()).withCloseable { out ->
                jar.entries().each { entry ->
                    byte[] content = jar.getInputStream(entry).bytes
                    if (entry.name.endsWith('.class') && new String(content, 'ISO-8859-1').contains('org/apache/poi/')) {
                        content = adaptClass(content)
                        adapted++
                    }
                    ZipEntry copy = new ZipEntry(entry.name)
                    copy.time = entry.time
                    out.putNextEntry(copy)
                    out.write(content)
                    out.closeEntry()
                }
            }
        }
        if (adapted == 0) {
            throw new GradleException("${inputJar.get().asFile.name} has no classes that use POI")
        }
    }

    static byte[] adaptClass(byte[] content) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS)
        new ClassReader(content).accept(new PoiCalls(new ClassRemapper(writer, new SimpleRemapper(Opcodes.ASM9, COLORS))), 0)
        return writer.toByteArray()
    }

    static class PoiCalls extends ClassVisitor {

        PoiCalls(ClassVisitor next) {
            super(Opcodes.ASM9, next)
        }

        @Override
        MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            return new PoiCallsInMethod(super.visitMethod(access, name, descriptor, signature, exceptions))
        }
    }

    static class PoiCallsInMethod extends MethodVisitor {

        PoiCallsInMethod(MethodVisitor next) {
            super(Opcodes.ASM9, next)
        }

        @Override
        void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
            String receiver = owner.startsWith('org/apache/poi/') ? REDIRECTS[name + descriptor] : null
            if (receiver != null && owner.endsWith(receiver)) {
                super.visitMethodInsn(Opcodes.INVOKESTATIC, COMPAT, name, descriptor.replaceFirst(/\(/, "(L$USERMODEL$receiver;"), false)
            } else if (owner == XSSF_COLOR && name == '<init>' && descriptor == '(Ljava/awt/Color;)V') {
                // POI 5's constructor also takes the workbook's palette, where null means the default one
                super.visitInsn(Opcodes.ACONST_NULL)
                super.visitMethodInsn(opcode, owner, name, '(Ljava/awt/Color;Lorg/apache/poi/xssf/usermodel/IndexedColorMap;)V', false)
            } else if (owner.endsWith('CellStyle') && owner.startsWith('org/apache/poi/') && name.endsWith('Enum')) {
                super.visitMethodInsn(opcode, owner, name - 'Enum', descriptor, isInterface)
            } else {
                super.visitMethodInsn(opcode, owner, name, descriptor, isInterface)
            }
        }
    }
}
