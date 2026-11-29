import static org.jocl.CL.*;

import java.nio.charset.StandardCharsets;
import org.jocl.Pointer;
import org.jocl.Sizeof;
import org.jocl.cl_command_queue;
import org.jocl.cl_context;
import org.jocl.cl_context_properties;
import org.jocl.cl_device_id;
import org.jocl.cl_kernel;
import org.jocl.cl_mem;
import org.jocl.cl_platform_id;
import org.jocl.cl_program;

/**
 * Versão paralela na GPU (OpenCL / JOCL): envia o texto e a palavra em UTF-8
 * para a GPU e executa uma thread por posição do texto para verificar ocorrências.
 */
public class ParallelGPU {

    private static final String KERNEL_SOURCE =
        "__kernel void contar(__global const char* texto, int n,\n"
        + "                     __global const char* palavra, int m,\n"
        + "                     __global int* total) {\n"
        + "    int i = get_global_id(0);\n"
        + "    if (i + m > n) return;\n"
        + "    if (i > 0 && texto[i - 1] != ' ') return;\n"
        + "    if (i + m < n && texto[i + m] != ' ') return;\n"
        + "    for (int k = 0; k < m; k++) {\n"
        + "        if (texto[i + k] != palavra[k]) return;\n"
        + "    }\n"
        + "    atomic_inc(total);\n"
        + "}\n";

    private static volatile boolean inicializado = false;
    private static cl_context context;
    private static cl_command_queue commandQueue;
    private static cl_program program;
    private static cl_kernel kernel;
    private static String nomeDispositivo = "Desconhecido";

    @SuppressWarnings("deprecation")
    private static synchronized void inicializar() {
        if (inicializado) {
            return;
        }

        int[] numPlatformsArray = new int[1];
        int res = clGetPlatformIDs(0, null, numPlatformsArray);
        if (res != CL_SUCCESS || numPlatformsArray[0] <= 0) {
            throw new RuntimeException("Nenhuma plataforma OpenCL encontrada (código " + res + ").");
        }

        cl_platform_id[] platforms = new cl_platform_id[numPlatformsArray[0]];
        clGetPlatformIDs(platforms.length, platforms, null);

        cl_platform_id selectedPlatform = null;
        cl_device_id selectedDevice = null;

        for (cl_platform_id platform : platforms) {
            int[] numDevicesArray = new int[1];
            int devRes = clGetDeviceIDs(platform, CL_DEVICE_TYPE_GPU, 0, null, numDevicesArray);
            if (devRes == CL_SUCCESS && numDevicesArray[0] > 0) {
                cl_device_id[] devices = new cl_device_id[numDevicesArray[0]];
                clGetDeviceIDs(platform, CL_DEVICE_TYPE_GPU, devices.length, devices, null);
                selectedPlatform = platform;
                selectedDevice = devices[0];
                break;
            }
        }

        if (selectedPlatform == null || selectedDevice == null) {
            throw new RuntimeException("Nenhuma GPU com suporte a OpenCL encontrada.");
        }

        setExceptionsEnabled(true);

        long[] nameSize = new long[1];
        clGetDeviceInfo(selectedDevice, CL_DEVICE_NAME, 0, null, nameSize);
        byte[] nameBytes = new byte[(int) nameSize[0]];
        clGetDeviceInfo(selectedDevice, CL_DEVICE_NAME, nameBytes.length, Pointer.to(nameBytes), null);
        nomeDispositivo = new String(nameBytes, StandardCharsets.UTF_8).replace("\0", "").trim();

        cl_context_properties contextProperties = new cl_context_properties();
        contextProperties.addProperty(CL_CONTEXT_PLATFORM, selectedPlatform);

        context = clCreateContext(
            contextProperties, 1, new cl_device_id[]{ selectedDevice }, null, null, null);
        commandQueue = clCreateCommandQueue(context, selectedDevice, 0, null);
        program = clCreateProgramWithSource(
            context, 1, new String[]{ KERNEL_SOURCE }, null, null);
        clBuildProgram(program, 0, null, null, null, null);
        kernel = clCreateKernel(program, "contar", null);

        Runtime.getRuntime().addShutdownHook(new Thread(ParallelGPU::liberarRecursos));
        inicializado = true;
    }

    private static void liberarRecursos() {
        if (kernel != null) {
            clReleaseKernel(kernel);
            kernel = null;
        }
        if (program != null) {
            clReleaseProgram(program);
            program = null;
        }
        if (commandQueue != null) {
            clReleaseCommandQueue(commandQueue);
            commandQueue = null;
        }
        if (context != null) {
            clReleaseContext(context);
            context = null;
        }
        inicializado = false;
    }

    public static String getNomeDispositivo() {
        inicializar();
        return nomeDispositivo;
    }

    public static int contar(String texto, String palavra) {
        if (texto == null || palavra == null || texto.isEmpty() || palavra.isEmpty()) {
            return 0;
        }

        inicializar();

        byte[] textoBytes = texto.getBytes(StandardCharsets.UTF_8);
        byte[] palavraBytes = palavra.getBytes(StandardCharsets.UTF_8);

        if (palavraBytes.length > textoBytes.length) {
            return 0;
        }

        int[] total = new int[]{ 0 };
        cl_mem memTexto = null;
        cl_mem memPalavra = null;
        cl_mem memTotal = null;

        try {
            memTexto = clCreateBuffer(
                context,
                CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
                (long) Sizeof.cl_char * textoBytes.length,
                Pointer.to(textoBytes),
                null);

            memPalavra = clCreateBuffer(
                context,
                CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
                (long) Sizeof.cl_char * palavraBytes.length,
                Pointer.to(palavraBytes),
                null);

            memTotal = clCreateBuffer(
                context,
                CL_MEM_READ_WRITE | CL_MEM_COPY_HOST_PTR,
                Sizeof.cl_int,
                Pointer.to(total),
                null);

            clSetKernelArg(kernel, 0, Sizeof.cl_mem, Pointer.to(memTexto));
            clSetKernelArg(kernel, 1, Sizeof.cl_int, Pointer.to(new int[]{ textoBytes.length }));
            clSetKernelArg(kernel, 2, Sizeof.cl_mem, Pointer.to(memPalavra));
            clSetKernelArg(kernel, 3, Sizeof.cl_int, Pointer.to(new int[]{ palavraBytes.length }));
            clSetKernelArg(kernel, 4, Sizeof.cl_mem, Pointer.to(memTotal));

            clEnqueueNDRangeKernel(
                commandQueue,
                kernel,
                1,
                null,
                new long[]{ textoBytes.length },
                null,
                0,
                null,
                null);

            clEnqueueReadBuffer(
                commandQueue,
                memTotal,
                CL_TRUE,
                0,
                Sizeof.cl_int,
                Pointer.to(total),
                0,
                null,
                null);
        } finally {
            if (memTexto != null) clReleaseMemObject(memTexto);
            if (memPalavra != null) clReleaseMemObject(memPalavra);
            if (memTotal != null) clReleaseMemObject(memTotal);
        }

        return total[0];
    }
}
