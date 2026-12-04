#version 120
// Port of Alex's Caves watcher_blur.fsh: sharp centre, blurred edges (radial vignette blur)
uniform sampler2D DiffuseSampler;
uniform sampler2D BlurSampler;
uniform vec2 OutSize;
uniform float _FOV;
varying vec2 texCoord;
void main() {
    vec4 sharp = texture2D(DiffuseSampler, texCoord);
    vec4 blur = texture2D(BlurSampler, texCoord);
    float d = length(vec3(1.0, (2.0 * texCoord - 1.0) * vec2(OutSize.x / OutSize.y, 1.0) * tan(radians(_FOV / 2.0))));
    gl_FragColor = vec4((sharp - blur + blur * d * d).rgb, 1.0);
}
