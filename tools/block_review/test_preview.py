"""The colored outline must surround an opaque body in every gallery view."""
from io import BytesIO
from unittest import TestCase, main

import numpy as np
from PIL import Image

from preview import CORNERS, render


class HullFixture:
    geo = {}
    native = {}

    def __init__(self, cubes):
        self.cubes = cubes

    def components(self, key):
        return [(key, 0, 0, (0, 0, 0))]

    def model(self, key):
        elements = []
        for low, high, color in [(0, 16, 'body'), (17, -1, 'outline')]:
            if self.cubes:
                elements.append({'from':[low]*3, 'to':[high]*3,
                                 'faces':{side:{'texture':color} for side in CORNERS}})
            else:
                for corners in CORNERS.values():
                    # Authored baked quads wind in the opposite order to the UV image.
                    points = low + (high-low)*corners[[0, 3, 2, 1]]
                    vertices = [value for point in points for value in (*point, 0.5, 0.5)]
                    elements.append({'_quad':vertices, 'texture':color})
        return elements, {}

    def read(self, section, name, ext):
        png = BytesIO()
        Image.new('RGB', (1,1), {'body':'red', 'outline':'blue'}[name]).save(png,'PNG')
        return png.getvalue()


class PreviewTest(TestCase):
    def test_inward_shell_surrounds_body(self):
        for cubes in (True, False):
            fixture = HullFixture(cubes)
            for view in range(4):
                with self.subTest(cubes=cubes, view=view):
                    pixels = np.array(Image.open(BytesIO(render(fixture,'sample',view,96))))
                    body = pixels[:,:,0] > 0
                    outline = pixels[:,:,2] > 0
                    self.assertTrue(body[48,48])
                    self.assertFalse(outline[48,48])
                    self.assertGreater(outline.sum(), 0)
                    self.assertGreater(body.sum(), 2*outline.sum())


if __name__ == '__main__':
    main()
