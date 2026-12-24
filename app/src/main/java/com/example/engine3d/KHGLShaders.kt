package com.example.engine3d

import android.opengl.GLES20

object KHGLShaders {

    const val MESH_VERTEX_SHADER = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec2 aTexCoord;

        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec2 vTexCoord;

        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
            vTexCoord = aTexCoord;
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    const val MESH_FRAGMENT_SHADER = """
        precision mediump float;

        uniform vec3 uCameraPos;
        uniform vec4 uBaseColor;
        uniform float uSpecular;
        uniform float uShininess;
        uniform float uHasTexture;
        uniform sampler2D uTexture;

        uniform vec3 uLightDir;
        uniform vec3 uLightColor;
        uniform vec3 uFillDir;
        uniform vec3 uFillColor;
        uniform vec3 uSkyColor;
        uniform vec3 uGroundColor;
        uniform vec3 uHighlightColor;
        uniform float uHighlightStrength;
        uniform float uBlueprintMode;

        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec2 vTexCoord;

        void main() {
            vec3 N = normalize(vWorldNormal);
            vec3 V = normalize(uCameraPos - vWorldPos);
            // Flip normal for two-sided thin furniture surfaces
            if (dot(N, V) < 0.0) {
                N = -N;
            }

            vec4 albedo = uBaseColor;
            if (uHasTexture > 0.5) {
                vec4 texel = texture2D(uTexture, vTexCoord);
                albedo = vec4(texel.rgb * mix(vec3(1.0), uBaseColor.rgb, 0.15), texel.a * uBaseColor.a);
            }

            if (uBlueprintMode > 0.5) {
                float rim = pow(1.0 - max(dot(N, V), 0.0), 1.8);
                float ndl = max(dot(N, normalize(uLightDir)), 0.0);
                vec3 bpBase = vec3(0.08, 0.25, 0.35);
                vec3 bpLine = vec3(0.55, 0.87, 0.96);
                vec3 bp = mix(bpBase, bpLine, rim * 0.85 + ndl * 0.28);
                bp = mix(bp, uHighlightColor, uHighlightStrength * 0.55);
                gl_FragColor = vec4(bp, albedo.a);
                return;
            }

            // Hemisphere sky/ground ambient bounce
            float hemi = N.y * 0.5 + 0.5;
            vec3 ambient = mix(uGroundColor, uSkyColor, hemi) * albedo.rgb;

            // Key directional light
            vec3 L = normalize(uLightDir);
            float diffKey = max(dot(N, L), 0.0);
            vec3 diffuseKey = uLightColor * diffKey * albedo.rgb;

            // Soft fill light
            vec3 L2 = normalize(uFillDir);
            float diffFill = max(dot(N, L2), 0.0);
            vec3 diffuseFill = uFillColor * diffFill * albedo.rgb;

            // Blinn-Phong specular
            vec3 H = normalize(L + V);
            float specPow = pow(max(dot(N, H), 0.0), uShininess);
            vec3 spec = uLightColor * (specPow * uSpecular * 0.55);

            // Subtle Fresnel rim for silhouette clarity
            float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0);
            vec3 rimLight = uSkyColor * rim * 0.12;

            vec3 color = ambient + diffuseKey + diffuseFill + spec + rimLight;
            color = mix(color, uHighlightColor, uHighlightStrength);
            color = clamp(color, 0.0, 1.0);
            gl_FragColor = vec4(color, albedo.a);
        }
    """

    const val LINE_VERTEX_SHADER = """
        uniform mat4 uMVPMatrix;
        attribute vec3 aPosition;
        void main() {
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    const val LINE_FRAGMENT_SHADER = """
        precision mediump float;
        uniform vec4 uColor;
        void main() {
            gl_FragColor = uColor;
        }
    """

    fun compileProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vShader)
        GLES20.glAttachShader(program, fShader)
        GLES20.glLinkProgram(program)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            error("GL program link failed: $log")
        }
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error("GL shader compile failed: $log")
        }
        return shader
    }
}
