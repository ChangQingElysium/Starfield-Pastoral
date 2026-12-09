#version 150

// The galaxy dagger's departure silhouette, into its low-resolution mask. Position is relative to
// the camera; Offset is the silhouette's feet, also relative to the camera.

in vec3 Position;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 Offset;

out vec3 local;
out float code;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    local = Position - Offset;
    code = Color.r;
}
