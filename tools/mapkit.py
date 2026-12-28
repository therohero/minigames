"""Building kit for the SkyWars maps: land, trees, houses, furniture and street props.

Prefabs are Maps of their own whose front faces west (-x), which is towards the middle once they are placed on the +x side."""
import math

DIRS = {'north': (0, -1), 'east': (1, 0), 'south': (0, 1), 'west': (-1, 0)}
TURN = {'north': 'east', 'east': 'south', 'south': 'west', 'west': 'north'}
FLIP = {'north': 'south', 'south': 'north'}
SOFT = ('short_grass', 'tall_grass', 'fern', 'dead_bush', 'poppy', 'dandelion', 'azure_bluet', 'cornflower', 'allium', 'orchid', 'daisy', 'tulip', 'lily', 'sunflower', 'lilac', 'rose', 'peony', 'carpet', 'vine', 'mushroom', 'leaf_litter', 'torch', 'lantern', 'rail', 'berry', 'snow', 'campfire', 'petals', 'cluster', '_bud', 'button', 'pressure_plate', 'potted', 'flower_pot', 'candle', 'banner', 'chain', 'end_rod', 'wildflowers', 'sprouts', 'roots', 'dripleaf', 'dripstone', 'cake', 'bush', 'propagule', 'lily_pad', 'sugar_cane', 'fan', 'eyeblossom', 'wheat', 'carrots', 'potatoes', 'beetroots', 'cobweb')
THIN = SOFT + ('_slab', '_stairs', '_fence', '_wall', '_pane', 'iron_bars', 'chest', 'ladder', 'water', 'rod', 'table', 'anvil', 'trapdoor', 'door', 'leaves', 'cactus', 'bed', 'pot', 'bell', 'lectern', 'cauldron', 'grindstone', 'stonecutter', 'bamboo', 'scaffolding', 'composter', 'hopper', 'brewing', 'daylight', 'conduit', 'skull', 'head', 'gate', 'sign', 'hook', 'azalea', 'path', 'farmland', 'campfire', 'dragon_egg', 'sea_pickle', 'coral')
BACK = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}


PLANT = ('short_grass', 'fern', 'bush', 'firefly_bush', 'sweet_berry_bush', 'azure_bluet', 'cornflower', 'allium', 'poppy', 'dandelion', 'oxeye_daisy', 'blue_orchid', 'wildflowers', 'spruce_sapling', 'azalea', 'flowering_azalea', 'large_fern', 'tall_grass')
SOIL = ('grass_block', 'moss_block', 'dirt', 'coarse_dirt', 'rooted_dirt', 'podzol', 'farmland', 'mud')
TALL = ('large_fern', 'tall_grass', 'sunflower', 'lilac', 'rose_bush', 'peony')


def hash01(*k):
    h = 0x9E3779B97F4A7C15
    for v in k:
        h = (h ^ (int(v) & 0xffffffff)) * 0xBF58476D1CE4E5B9 & 0xffffffffffffffff
        h ^= h >> 27
        h = h * 0x94D049BB133111EB & 0xffffffffffffffff
        h ^= h >> 31
    return h / (1 << 64)


def noise(x, y, z, scale, seed):
    """Smooth 3D noise from -1 to 1."""
    x, y, z = x / scale, y / scale, z / scale
    ix, iy, iz = math.floor(x), math.floor(y), math.floor(z)
    s = [t * t * (3 - 2 * t) for t in (x - ix, y - iy, z - iz)]
    v = 0
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                v += hash01(ix + a, iy + b, iz + c, seed) * (s[0] if a else 1 - s[0]) * (s[1] if b else 1 - s[1]) * (s[2] if c else 1 - s[2])
    return v * 2 - 1


class Map:
    def __init__(self):
        self.b, self.seats = {}, []
        self.cuts = set()  # air that also clears the place where this is put

    def set(self, x, y, z, name, **props):
        if name == 'sea_pickle': props['waterlogged'] = 'false'  # it is full of water by default
        p = (round(x), round(y), round(z))
        if name == 'air':
            self.b.pop(p, None)
            self.cuts.add(p)
        else:
            self.b[p] = (name, tuple(sorted(props.items())))
            self.cuts.discard(p)

    def get(self, x, y, z):
        v = self.b.get((round(x), round(y), round(z)))
        return v[0] if v else None

    def free(self, x, y, z, name, **props):
        if self.get(x, y, z) is None: self.set(x, y, z, name, **props)

    def top(self, x, z, below=200):
        """Highest solid block of a column."""
        for y in range(below, 0, -1):
            n = self.get(x, y, z)
            if n and not any(s in n for s in SOFT): return y
        return None

    def box(self, x1, y1, z1, x2, y2, z2, mat, **props):
        for x in range(min(x1, x2), max(x1, x2) + 1):
            for y in range(min(y1, y2), max(y1, y2) + 1):
                for z in range(min(z1, z2), max(z1, z2) + 1): self.set(x, y, z, pick(mat, x, y, z), **props)

    def disc(self, cx, y, cz, r, mat, inner=-1):
        for x in range(math.floor(cx - r), math.ceil(cx + r) + 1):
            for z in range(math.floor(cz - r), math.ceil(cz + r) + 1):
                if inner < math.hypot(x - cx, z - cz) <= r: self.set(x, y, z, pick(mat, x, y, z))

    def ball(self, cx, cy, cz, rx, ry, rz, mat, only=None):
        for x in range(math.floor(cx - rx), math.ceil(cx + rx) + 1):
            for y in range(math.floor(cy - ry), math.ceil(cy + ry) + 1):
                for z in range(math.floor(cz - rz), math.ceil(cz + rz) + 1):
                    if ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 + ((z - cz) / rz) ** 2 <= 1 and (only is None or only(x, y, z)): self.set(x, y, z, pick(mat, x, y, z))

    def line(self, a, b, mat, r=0.0, **props):
        n = max(1, math.ceil(max(abs(q - p) for p, q in zip(a, b)) * 2))
        for i in range(n + 1):
            x, y, z = (p + (q - p) * i / n for p, q in zip(a, b))
            if r <= 0: self.set(x, y, z, pick(mat, x, y, z), **props)
            else: self.ball(x, y, z, r, r, r, mat)

    def plants(self, land, share, kinds, seed, on=('grass_block', 'moss_block', 'podzol', 'coarse_dirt', 'dirt', 'rooted_dirt', 'pale_moss_block', 'sand', 'red_sand', 'orange_terracotta')):
        for (x, z), y in sorted(land.items()):
            if hash01(x, z, seed) < share and self.get(x, y, z) in on and self.get(x, y + 1, z) is None:
                k = kinds[int(hash01(z, x, seed + 9) * len(kinds))]
                if k in TALL: self.set(x, y + 1, z, k, half='lower'); self.set(x, y + 2, z, k, half='upper')
                elif k == 'leaf_litter': self.set(x, y + 1, z, k, segment_amount=1 + int(hash01(x, z, 5) * 4), facing=list(DIRS)[int(hash01(x, z, 6) * 4)])
                else: self.set(x, y + 1, z, k)

    def put(self, o, x, y, z, turns=0, mirror=False, swap=None):
        """Places a prefab with its origin at x, y, z, turned around that origin (0 = front west, 1 north, 2 east, 3 south)."""
        t = Map()
        t.stamp(o, 0, 0, turns, mirror, swap)
        for a, b, c in t.cuts:
            self.b.pop((a + x, b + y, c + z), None)
            self.cuts.add((a + x, b + y, c + z))
        for (a, b, c), v in t.b.items():
            self.b[a + x, b + y, c + z] = v
            self.cuts.discard((a + x, b + y, c + z))
        self.seats += [(a + x, b + y, c + z) for a, b, c in t.seats]

    def stamp(self, o, cx, cz, turns=0, mirror=False, swap=None):
        """Copies another map in, mirrored over the x axis and turned around the middle of this map."""
        def move(x, z):
            x, z = x + cx, z + cz
            if mirror: z = -z
            for _ in range(turns): x, z = -z, x
            return x, z
        for x, y, z in o.cuts:
            a, b = move(x, z)
            self.b.pop((a, y, b), None)
            self.cuts.add((a, y, b))
        for (x, y, z), (n, props) in o.b.items():
            pr = dict(props)
            if mirror:
                if pr.get('facing') in FLIP: pr['facing'] = FLIP[pr['facing']]
                if 'rotation' in pr: pr['rotation'] = (8 - pr['rotation']) % 16
                for k in ('shape', 'hinge'):
                    if k in pr: pr[k] = pr[k].replace('left', '?').replace('right', 'left').replace('?', 'right')
                pr = {FLIP.get(k, k): v for k, v in pr.items()}
            for _ in range(turns):
                if pr.get('facing') in TURN: pr['facing'] = TURN[pr['facing']]
                if pr.get('axis') in ('x', 'z'): pr['axis'] = 'z' if pr['axis'] == 'x' else 'x'
                if 'rotation' in pr: pr['rotation'] = (pr['rotation'] + 4) % 16
                side = {k: pr.pop(k) for k in TURN if k in pr}
                pr.update({TURN[k]: v for k, v in side.items()})
            a, b = move(x, z)
            self.b[a, y, b] = ((swap or {}).get(n, n), tuple(sorted(pr.items())))
        for x, y, z in o.seats:
            a, b = move(x, z)
            self.seats.append((a, y, b))

    def eight(self, make, r, swaps=({},)):
        a, b = round(r * math.cos(math.pi / 8)), round(r * math.sin(math.pi / 8))
        one = make()
        for i in range(8): self.stamp(one, a, b, i // 2, i % 2 == 1, swaps[i % len(swaps)])

    def four(self, make, x, z=0):
        """make(i) builds the i-th of four, so they can differ."""
        for i in range(4): self.stamp(make(i), x, z, i)

    # ---- furniture ----
    def chest(self, x, y, z, facing='west'): self.set(x, y, z, 'chest', facing=facing)
    def barrel(self, x, y, z, facing='up'): self.set(x, y, z, 'barrel', facing=facing)
    def stairs(self, x, y, z, kind, facing, half='bottom'): self.set(x, y, z, kind + '_stairs', facing=facing, half=half)
    def slab(self, x, y, z, kind, type='bottom'): self.set(x, y, z, kind + '_slab', type=type)

    def connect(self):
        """Joins fences, panes, bars and walls to their neighbours, and drops things that hang on or stand on nothing."""
        for (x, y, z), (n, pr) in sorted(self.b.items(), key=lambda e: -e[0][1]):
            d = dict(pr)
            if n not in ('vine', 'ladder') and not n.endswith(('_wall_banner', 'wall_torch')): continue
            side = next((k for k, v in pr if v == 'true'), 'north') if n == 'vine' else BACK[d['facing']]
            o = self.get(x + DIRS[side][0], y, z + DIRS[side][1])
            if not (o and not any(t in o for t in THIN)) and not (n == 'vine' and (o and 'leaves' in o or self.b.get((x, y + 1, z)) == (n, pr))): del self.b[x, y, z]
        for (x, y, z), (n, _) in list(self.b.items()):
            if n == 'vine' and self.get(x, y - 1, z) in ('chest', 'barrel'): del self.b[x, y, z]
        for (x, y, z), (n, pr) in sorted(self.b.items(), key=lambda e: e[0][1]):
            d = dict(pr)
            if 'lantern' in n and 'sea_' not in n and 'jack' not in n:
                if d.get('hanging') == 'true' and self.get(x, y + 1, z) in (None, 'ladder') or d.get('hanging') != 'true' and not self.get(x, y - 1, z): del self.b[x, y, z]
                continue
            stands = n.endswith(('carpet', '_door', 'pressure_plate', 'candle')) or n.startswith('potted') or n in ('snow', 'flower_pot', 'cake', 'leaf_litter', 'pink_petals', 'wildflowers') or any(n == s or n.endswith('_' + s) for s in SOFT[:19]) and 'moss' not in n
            if stands and d.get('half') != 'upper' and n != 'vine':
                o = self.get(x, y - 1, z)
                if o is None or o in ('water', 'vine') or n.startswith('potted') is False and n != 'snow' and any(o.endswith(t) for t in ('_door', 'carpet', '_pane', 'candle')): del self.b[x, y, z]
        for (x, y, z), (n, pr) in sorted(self.b.items(), key=lambda e: e[0][1]):
            o = self.get(x, y - 1, z)
            if n in PLANT or n.endswith('_tulip'):  # these need soil, or their own lower half
                if o != n and o not in SOIL or n in TALL and dict(pr).get('half') == 'lower' and self.get(x, y + 1, z) != n: del self.b[x, y, z]
            elif n == 'sand' and o in (None, 'vine'): self.b[x, y, z] = ('sandstone', ())
            elif 'lantern' in n and dict(pr).get('hanging') == 'true' and 'trapdoor' in (self.get(x, y + 1, z) or ''): del self.b[x, y, z]
        for (x, y, z), (n, pr) in list(self.b.items()):
            pane, fence, wall = n.endswith('_pane') or n in ('iron_bars',) or n.endswith('copper_bars'), n.endswith('_fence'), n.endswith('_wall')
            if not (pane or fence or wall): continue
            p = {}
            for d, (dx, dz) in DIRS.items():
                o = self.get(x + dx, y, z + dz)
                same = o and (o.endswith('_fence') if fence else (o.endswith(('_pane', 'bars')) or o.endswith('_wall')))
                full = o and not any(s in o for s in THIN) and o not in ('barrel', 'pumpkin', 'melon', 'shulker_box')
                p[d] = ('low' if same or full else 'none') if wall else ('true' if same or full else 'false')
            if wall: p['up'] = 'true'
            self.b[x, y, z] = (n, tuple(sorted(p.items())))


def pick(mat, x, y, z):
    """A block name, a function, or a list of names that form patches."""
    if isinstance(mat, str): return mat
    if callable(mat): return mat(round(x), round(y), round(z))
    v = noise(x, y, z, 3, 77) * .5 + .5 + (hash01(round(x), round(y), round(z), 3) - .5) * .5
    return mat[min(len(mat) - 1, max(0, int(v * len(mat))))]


# ---- land ----
def mix(*parts):
    """Random single blocks: mix('stone', 6, 'andesite', 3)."""
    names, total = parts[::2], sum(parts[1::2])
    def at(x, y, z):
        v = hash01(x, y, z, 21) * total
        for n, w in zip(names, parts[1::2]):
            v -= w
            if v < 0: return n
        return names[-1]
    return at


def veins(a, b, share=.3, scale=2.6, seed=17):
    """Mostly a, with b in soft patches and a few single blocks: calm rock."""
    def at(x, y, z):
        v = noise(x, y, z, scale, seed) * .5 + .5 + (hash01(x, y, z, seed) - .5) * .22
        return b if v < .5 - (.5 - share) * .55 else a
    return at


def ease(m, kinds, share=.6, below=.25, seed=3):
    """Softens rock and paving: stairs in the steps on top and turned stairs under the overhangs. kinds: {block: kind of stairs}."""
    new = {}
    for (x, y, z), (n, _) in m.b.items():
        k = kinds.get(n)
        if not k: continue
        v = hash01(x, y, z, seed)
        for q, half, odds in ((1, 'bottom', share), (-1, 'top', below)):
            p = (x, y + q, z)
            if v > odds or p in m.b or p in m.cuts or (x, y + 2 * q, z) in m.b: continue
            f = [d for d, (dx, dz) in DIRS.items() if m.get(x + dx, y + q, z + dz) in kinds]
            if len(f) == 1: new[p] = (k + '_stairs', (('facing', f[0]), ('half', half)))
            elif len(f) == 2 and BACK[f[0]] != f[1] and v < odds * .6: new[p] = (k + '_slab', (('type', half),))
    keep = {(x + a, z + b) for x, _, z in m.seats for a in (-1, 0, 1) for b in (-1, 0, 1)}
    for p, v in new.items():
        if (p[0], p[2]) not in keep: m.b[p] = v


def strata(names, tall=2.0, wave=2.5, seed=5):
    """Level bands that bend a little."""
    return lambda x, y, z: names[int((y + wave * noise(x, 0, z, 9, seed)) / tall + 400) % len(names)]


def circle(cx, cz, r, wob=.08, seed=1, sx=1, sz=1):
    """Distance from the middle for land(): 0 in the middle, 1 at the edge."""
    def at(x, z):
        a = math.atan2(z - cz, x - cx)
        return math.hypot((x - cx) / sx, (z - cz) / sz) / (r * (1 + wob * noise(math.cos(a) * 3, 0, math.sin(a) * 3, 1, seed)))
    return at


def arc(r, width, spread, wob=.1, seed=1, taper=.35):
    """Crescent around the middle of the map, centred on the +x axis; spread is half its angle."""
    def at(x, z):
        a, d = math.atan2(z, x), math.hypot(x, z)
        w = width / 2 * (1 - taper * (a / spread) ** 2) * (1 + wob * noise(x, 0, z, 6, seed))
        return max(abs(d - r) / w, 0) if abs(a) < spread - .12 else math.hypot(abs(d - r) / w, (abs(a) - spread + .12) / .12)
    return at


def land(m, reach, shape, y, layers, depth, power=.5, rough=0.0, finger=0.0, height=None, seed=1, at=(0, 0)):
    """Floating land. layers: [(how many blocks, material), ...] from the top; finger: extra spikes below. Returns {(x, z): surface y}."""
    out = {}
    for x in range(at[0] - reach, at[0] + reach + 1):
        for z in range(at[1] - reach, at[1] + reach + 1):
            t = shape(x, z)
            if t > 1: continue
            h = y + (round(height(x, z, t)) if height else 0)
            d = 2 + depth * max(0, 1 - t * t) ** power * (1 + rough * noise(x, 0, z, 3, seed + 3))
            f = noise(x, 0, z, 2.2, seed + 7)
            if finger and f > .25: d += finger * (f - .25) * 2.2
            low = min(h, round(y - d))
            for yy in range(low, h + 1):
                q = h - yy
                for n, mat in layers:
                    q -= n
                    if q < 0: break
                m.set(x, yy, z, pick(mat, x, yy, z))
            if finger and f > .55 and t < .95: m.set(x, low - 2, z, pick(layers[-1][1], x, low, z))
            out[x, z] = h
    return out


def paint(m, ground, mat, where):
    """Changes the surface wherever where(x, z) holds."""
    for (x, z), y in ground.items():
        if where(x, z) and m.get(x, y + 1, z) is None: m.set(x, y, z, pick(mat, x, y, z))


def way(a, b, width, wave=0.0, seed=1):
    """Condition for paint(): a slightly ragged path from a to b."""
    dx, dz = b[0] - a[0], b[1] - a[1]
    n = math.hypot(dx, dz) or 1
    def on(x, z):
        t = max(0, min(1, ((x - a[0]) * dx + (z - a[1]) * dz) / n / n))
        s = wave * math.sin(t * math.pi * 2)
        return math.hypot(x - a[0] - dx * t + dz / n * s, z - a[1] - dz * t - dx / n * s) <= width + .7 * noise(x, 0, z, 1.7, seed)
    return on


def pond(m, ground, x, z, r, shore, bed='clay', plant=True, seed=1):
    for (a, c), y in ground.items():
        d = math.hypot(a - x, c - z) + .8 * noise(a, 0, c, 2, seed)
        if d > r + 1.8: continue
        for q in range(1, 4): m.set(a, y + q, c, 'air')
        if d <= r and ground.get((x, z)) == y and all(ground.get((a + i, c + j)) == y for i, j in DIRS.values()):
            m.set(a, y, c, 'water'); m.set(a, y - 1, c, bed)
            if plant and hash01(a, c, seed) < .14: m.set(a, y + 1, c, 'lily_pad')
        elif shore: m.set(a, y, c, pick(shore, a, y, c))


def boulder(m, ground, x, z, r, mat, seed=1, tall=1.0):
    y = ground.get((round(x), round(z)))
    if y is not None: m.ball(x, y + .3, z, r, r * tall, r, mat, lambda i, j, k: j >= y - 1 and hash01(i, j, k, seed) < .93)


def bridge(m, a, b, kind, sag=2.0, width=1, gaps=0.0, rail=None, seed=1):
    """Planks from a to b (x, y, z), hanging through in the middle. gaps: share of missing planks."""
    n = round(max(abs(b[0] - a[0]), abs(b[2] - a[2])))
    along = abs(b[0] - a[0]) >= abs(b[2] - a[2])
    for i in range(n + 1):
        t = i / n
        x, z = round(a[0] + (b[0] - a[0]) * t), round(a[2] + (b[2] - a[2]) * t)
        y = a[1] + (b[1] - a[1]) * t - sag * 4 * t * (1 - t)
        q = math.floor(y + .5)
        half = 'top' if y + .5 - q >= .5 else 'bottom'
        for w in range(-(width // 2), width - width // 2):
            px, pz = (x, z + w) if along else (x + w, z)
            if 0 < i < n and hash01(i, w, seed) < gaps: continue
            if m.get(px, q, pz) is None and m.get(px, q + 1, pz) is None: m.set(px, q, pz, kind + '_slab', type=half)
        if rail and i % 3 == 0:
            for w in (-(width // 2) - 1, width - width // 2):
                px, pz = (x, z + w) if along else (x + w, z)
                if m.get(px, q, pz) is None: m.set(px, q, pz, kind + '_slab', type='top'); m.set(px, q + 1, pz, rail)


# ---- trees ----
def clump(m, x, y, z, r, leaves, seed=0, flat=.55):
    """A cushion of leaves with a ragged edge."""
    for i in range(math.floor(x - r - 1), math.ceil(x + r + 2)):
        for k in range(math.floor(z - r - 1), math.ceil(z + r + 2)):
            for j in range(math.floor(y - r), math.ceil(y + r + 1)):
                d = math.sqrt((i - x) ** 2 + ((j - y) / flat) ** 2 + (k - z) ** 2) / r
                if d < .9 + .3 * noise(i, j, k, 1.7, seed) and (j >= y - 1 or d < .55): m.free(i, j, k, pick(leaves, i, j, k))


def limb(m, points, log, r=0.0):
    for a, b in zip(points, points[1:]): m.line(a, b, log, r)


def bent(m, x, y, z, h, lean, log, leaves, size=4.0, thick=.6, seed=1, limbs=3):
    """A wind-bent tree: a curved trunk, a few limbs and a flat cushion of leaves on each."""
    lx, lz = lean
    at = lambda t: (x + lx * t ** 1.7, y + h * t, z + lz * t ** 1.7)
    pts = [at(i / 6) for i in range(7)]
    limb(m, pts[:4], log, thick); limb(m, pts[3:], log, max(0, thick - .5))
    for i in range(4):
        a = i * math.pi / 2 + seed
        m.line((x, y, z), (x + (thick + 1.4) * math.cos(a), y - 1.4, z + (thick + 1.4) * math.sin(a)), log)
    ends = [(*pts[-1], size)]
    for i in range(limbs):
        a = math.atan2(lz, lx) + (i - (limbs - 1) / 2) * 2.1 + .5 * hash01(i, seed)
        s = at(.55 + .12 * i)
        e = (s[0] + size * 1.15 * math.cos(a), s[1] + h * .22, s[2] + size * 1.15 * math.sin(a))
        m.line(s, e, log); ends.append((*e, size * .72))
    for i, (a, b, c, r) in enumerate(ends): clump(m, a, b + 1, c, r, leaves, seed + i)


def fir(m, x, y, z, h, log='spruce_log', leaves='spruce_leaves', seed=1):
    """A tall, thin fir with ragged tiers and roots."""
    m.box(x, y, z, x, y + h - 1, z, log)
    for i, (dx, dz) in enumerate(DIRS.values()):
        if hash01(x, z, i, seed) < .75: m.set(x + dx, y, z + dz, log.replace('_log', '_wood')); hash01(z, x, i, seed) < .35 and m.set(x + dx, y + 1, z + dz, log.replace('_log', '_wood'))
    bare = 3 + int(hash01(x, z, seed) * 3)
    for q in range(bare, h + 2):
        t = (q - bare) / (h + 1 - bare)
        r = (1 - t) ** .8 * h * .2 * (1.1 if (q - bare) % 3 == 0 else .75 if (q - bare) % 3 == 1 else .45) + .55
        for dx in range(-5, 6):
            for dz in range(-5, 6):
                if math.hypot(dx, dz) <= r + (hash01(x + dx, q, z + dz, seed) - .6) * 1.1: m.free(x + dx, y + q, z + dz, pick(leaves, x + dx, y + q, z + dz))
    for q in range(2, bare + 2):  # dead branches
        for i, (dx, dz) in enumerate(DIRS.values()):
            if hash01(x, q, z, seed + i) < .3: m.free(x + dx, y + q, z + dz, log.replace('_log', '_fence'))
    m.free(x, y + h + 1, z, pick(leaves, x, y, z))


def palm(m, x, y, z, h, lean=(1.5, 0), log='jungle_log', leaves='jungle_leaves', size=4):
    """A leaning palm whose fronds hang down at the tips."""
    for i in range(h + 1):
        t = i / h
        m.set(x + lean[0] * t * t, y + i, z + lean[1] * t * t, log)
    a, b, c = round(x + lean[0]), y + h + 1, round(z + lean[1])
    m.set(a, b, c, leaves)
    for i in range(8):
        w = i * math.pi / 4 + .2
        for k in range(1, size + (i % 2 == 0)): m.free(a + k * math.cos(w), b + (1 if k == 1 and i % 2 else 0) - max(0, k - 2), c + k * math.sin(w), leaves)


def vines(m, share, seed, on):
    for (x, y, z), (n, _) in sorted(m.b.items()):
        if n not in on: continue
        for d, (dx, dz) in DIRS.items():
            back = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}[d]
            if hash01(x, y, z, seed + dx * 3 + dz) < share:
                for k in range(1 + int(hash01(z, y, x, seed) * 4)):
                    if m.get(x + dx, y - k, z + dz) is not None or m.get(x + dx, y - k - 1, z + dz) in ('chest', 'barrel'): break
                    m.set(x + dx, y - k, z + dz, 'vine', **{back: 'true'})


# ---- walls, roofs and houses ----
def steps(m, x1, z1, x2, z2, y, kind, half='bottom'):
    """One ring of stairs that rise towards the inside, with proper corners."""
    for x in range(x1 + 1, x2):
        m.set(x, y, z1, kind + '_stairs', facing='south', half=half); m.set(x, y, z2, kind + '_stairs', facing='north', half=half)
    for z in range(z1 + 1, z2):
        m.set(x1, y, z, kind + '_stairs', facing='east', half=half); m.set(x2, y, z, kind + '_stairs', facing='west', half=half)
    for x, z, f in ((x1, z1, 'east'), (x2, z1, 'south'), (x2, z2, 'west'), (x1, z2, 'north')): m.set(x, y, z, kind + '_stairs', facing=f, half=half, shape='outer_right')


def gable(m, d, w, y, kind, trim, wall):
    """A pitched roof over 0..d-1, 0..w-1 with the ridge along x."""
    k = 0
    while -1 + k < w - k:
        a, b = -1 + k, w - k
        for x in range(-1, d + 1):
            s = trim if x in (-1, d) else kind
            m.set(x, y + k, a, s + '_stairs', facing='south'); m.set(x, y + k, b, s + '_stairs', facing='north')
        for x in (0, d - 1):
            for z in range(a + 1, b): m.set(x, y + k, z, pick(wall, x, y + k, z))
        k += 1
    if -1 + k == w - k:
        for x in range(-1, d + 1): m.slab(x, y + k, w - k, trim if x in (-1, d) else kind)
    for x in (0, d - 1): m.set(x, y + max(1, k // 2), w // 2, 'glass') if k > 3 else None


def hip(m, x1, z1, x2, z2, y, kind, top=None):
    while x1 < x2 and z1 < z2:
        steps(m, x1, z1, x2, z2, y, kind)
        x1, z1, x2, z2, y = x1 + 1, z1 + 1, x2 - 1, z2 - 1, y + 1
    if x1 <= x2 and z1 <= z2: m.box(x1, y, z1, x2, y, z2, kind + '_slab', type='bottom')
    if top: m.set((x1 + x2) // 2, y + 1, (z1 + z2) // 2, top)


def eave(m, d, w, y, kind):
    """A wide pagoda eave whose corners turn up."""
    steps(m, -2, -2, d + 1, w + 1, y, kind); steps(m, -1, -1, d, w, y + 1, kind)
    for x, z in ((-2, -2), (d + 1, -2), (d + 1, w + 1), (-2, w + 1)): m.slab(x, y + 1, z, kind)


class Style:
    def __init__(self, base, wall, frame, floor, roof, glass='glass_pane', wood='oak', trim=None, light='lantern', gable=None, colors=('red', 'white')):
        self.base, self.wall, self.frame, self.floor, self.roof, self.glass, self.wood, self.light, self.colors = base, wall, frame, floor, roof, glass, wood, light, colors
        self.trim, self.gable = trim or roof, gable or wall


def house(d, w, h, st, floors=1, roof='gable', rooms=('living',), loot=(), seed=1, shutters=True, door=True):
    """d deep, w wide (odd), h high per floor. rooms: what each floor is for; loot: (floor, 'chest' or 'barrel')."""
    m = Map()
    mid = w // 2
    for f in range(floors):
        y = f * (h + 1)
        m.box(0, y, 0, d - 1, y, w - 1, st.floor if f else st.base)
        if f == 0: m.box(1, 0, 1, d - 2, 0, w - 2, st.floor)
        m.box(1, y + 1, 1, d - 2, y + h, w - 2, 'air')
        for x in range(d):
            for z in range(w):
                if 0 < x < d - 1 and 0 < z < w - 1: continue
                along = x if z in (0, w - 1) else z
                n = d if z in (0, w - 1) else w
                out = 'north' if z == 0 else 'south' if z == w - 1 else 'west' if x == 0 else 'east'
                post = along in (0, n - 1) or n > 9 and along == n // 2 and not (x == 0 and f == 0)
                window = not post and along % 3 == (n // 2) % 3 and not (x == 0 and z == mid and f == 0) and not (x == d - 1 and z <= 2)
                for q in range(1, h + 1):
                    if post: m.set(x, y + q, z, pick(st.frame, x, y + q, z))
                    elif window and 2 <= q <= h - 1: m.set(x, y + q, z, st.glass)
                    else: m.set(x, y + q, z, pick(st.wall, x, y + q, z))
                ox, oz = DIRS[out]
                if window and shutters:
                    for s in (-1, 1):
                        sx, sz = (s, 0) if out in ('north', 'south') else (0, s)
                        m.set(x + ox + sx, y + 2, z + oz + sz, st.wood + '_trapdoor', facing=out, open='true', half='bottom')
                    m.set(x + ox, y + 1, z + oz, st.wood + '_trapdoor', facing=out, open='false', half='top')
                    m.set(x + ox, y + 2, z + oz, 'potted_' + ('red_tulip', 'blue_orchid', 'dandelion', 'allium', 'azure_bluet', 'oxeye_daisy')[int(hash01(x, y, z, seed) * 6)])
        if floors > 1:
            if f: m.set(d - 2, y, 1, 'air')
            for q in range(1, h + 2 if f < floors - 1 else 1): m.set(d - 2, y + q, 1, 'ladder', facing='west')
    top = floors * (h + 1)
    m.box(0, top, 0, d - 1, top, w - 1, st.floor)
    for f in range(floors):
        avoid = {(1, mid), (2, mid)} if f == 0 else set()
        if floors > 1: avoid |= {(d - 2, 1), (d - 3, 1), (d - 2, 2)}
        room(m, 1, 1, d - 2, w - 2, f * (h + 1) + 1, h, rooms[f % len(rooms)], st, avoid, seed + f, [k for g, k in loot if g == f])
    if door:
        for q, half in ((1, 'lower'), (2, 'upper')): m.set(0, q, mid, st.wood + '_door', facing='east', half=half, hinge='left')
    else: m.box(0, 1, mid, 0, 2, mid, 'air')
    m.stairs(-1, 0, mid, st.trim, 'east')
    for s in (-1, 1):
        if mid + s * 1 not in (0, w - 1): m.set(-1, 3, mid + s, 'wall_torch' if h < 3 else st.trim + '_stairs', **(dict(facing='west') if h < 3 else dict(facing='east', half='top')))
    m.set(-1, 3, mid, st.trim + '_slab', type='top')
    for f in range(1, floors):  # beams that carry the next floor
        for x in range(d):
            for z, a in ((-1, 'south'), (w, 'north')): m.get(x, f * (h + 1), z) or m.set(x, f * (h + 1), z, st.trim + '_stairs', facing=a, half='top')
        for z in range(w): m.set(d, f * (h + 1), z, st.trim + '_stairs', facing='west', half='top')
    if roof == 'gable':
        gable(m, d, w, top, st.roof, st.trim, st.gable)
        if d >= 8 and w >= 9:
            for z, i in ((1, 1), (w - 2, -1)):
                c = d // 2
                m.box(c - 1, top + 1, z, c + 1, top + 3, z, st.gable); m.set(c, top + 2, z, st.glass); m.set(c, top + 2, z + i, 'air')
                for k in range(0, 3):
                    m.set(c - 1, top + 3, z - i + k * i, st.trim + '_stairs', facing='east'); m.set(c + 1, top + 3, z - i + k * i, st.trim + '_stairs', facing='west'); m.set(c, top + 4, z - i + k * i, st.trim + '_slab', type='bottom')
                    if k: m.set(c, top + 3, z - i + k * i, pick(st.gable, c, top, z))
    if roof in ('gable', 'hip') and h > 3:
        c = w - 3
        for q in range(0, top + w // 2 + 2): m.set(d, q, c, pick(st.base, d, q, c)); q < 3 and m.set(d, q, c + 1, pick(st.base, d, q, c + 1))
        m.set(d, 3, c + 1, 'cobblestone_slab', type='bottom'); m.set(d, top + w // 2 + 2, c, 'campfire', lit='true')
    if roof == 'hip': hip(m, -1, -1, d, w, top, st.roof)
    elif roof == 'pagoda':
        for f in range(1, floors): eave_ring(m, d, w, f * (h + 1), st.roof)
        eave(m, d, w, top, st.roof); hip(m, 0, 0, d - 1, w - 1, top + 2, st.roof)
    elif roof == 'flat':
        for x in range(d):
            for z in range(w):
                if x in (0, d - 1) or z in (0, w - 1): m.set(x, top + 1, z, pick(st.trim + '_slab' if (x + z) % 2 else st.frame if isinstance(st.frame, str) else st.frame[0], x, top, z))
    return m


def eave_ring(m, d, w, y, kind):
    """A narrow eave between two floors; the walls stay."""
    o = Map()
    steps(o, -1, -1, d, w, y, kind)
    for p, v in o.b.items(): m.b.setdefault(p, v)


# ---- furniture: every piece gets its cell and the direction that faces into the room ----
def seat(kind): return lambda m, x, y, z, f: m.set(x, y, z, kind + '_stairs', facing=BACK[f])
def stack(*names): return lambda m, x, y, z, f: [m.set(x, y + i, z, n) for i, n in enumerate(names) if n]
def machine(name, above=None, **pr):
    def make(m, x, y, z, f):
        m.set(x, y, z, name, facing=f, **pr)
        if above: m.set(x, y + 1, z, above)
    return make
def counter(kind, above=None): return lambda m, x, y, z, f: (m.set(x, y, z, kind + '_stairs', facing=BACK[f], half='top'), above and m.set(x, y + 1, z, above))
def bed(color):
    def make(m, x, y, z, f):
        a, b = x + DIRS[f][0], z + DIRS[f][1]
        if m.get(a, y, b): return
        m.set(x, y, z, color + '_bed', facing=BACK[f], part='head'); m.set(a, y, b, color + '_bed', facing=BACK[f], part='foot')
    return make
def art(color, below=None): return lambda m, x, y, z, f: (m.set(x, y + 1, z, color + '_wall_banner', facing=f), below and m.set(x, y, z, below + '_slab', type='bottom'))
def screen(m, x, y, z, f): m.set(x, y, z, 'polished_blackstone_slab', type='bottom'); m.set(x, y + 1, z, 'black_concrete')


def furniture(kind, st):
    a, b, w = st.colors[0], st.colors[-1], st.wood
    return {
        'living': [seat(w), seat(w), stack('bookshelf', 'potted_fern'), machine('furnace', w + '_slab', lit='true'), art(a, w), stack('jukebox'), counter(w, 'potted_poppy'), stack('decorated_pot'), stack('bookshelf', 'bookshelf'), counter('spruce', 'white_candle')],
        'bed': [bed(a), counter(w, 'candle'), bed(b), stack('bookshelf', 'potted_blue_orchid'), art(b, w), stack(w + '_planks', 'decorated_pot'), stack('loom'), counter(w, 'potted_allium')],
        'kitchen': [machine('smoker', None, lit='true'), counter('quartz', 'cake'), stack('water_cauldron'), counter('quartz', 'potted_red_mushroom'), machine('furnace', None, lit='true'), counter('quartz', 'sea_pickle'), stack('melon'), stack('composter'), counter('quartz', 'potted_fern')],
        'library': [stack('bookshelf', 'bookshelf', 'bookshelf'), machine('chiseled_bookshelf', 'bookshelf'), stack('bookshelf', 'bookshelf'), machine('lectern'), stack('bookshelf', 'chiseled_bookshelf', 'bookshelf'), stack('cartography_table', 'candle'), seat(w)],
        'smithy': [machine('blast_furnace', 'bricks', lit='true'), stack('lava_cauldron'), machine('grindstone', None, face='floor'), stack('raw_copper_block'), machine('stonecutter'), stack('water_cauldron'), stack('coal_ore', 'copper_ore'), stack('fletching_table'), stack('bricks', 'bricks')],
        'store': [stack('hay_block', a + '_wool'), stack('decorated_pot'), stack(w + '_planks', w + '_log'), stack('pumpkin'), stack('melon', a + '_carpet'), stack('bookshelf'), stack('composter'), stack('honeycomb_block', 'honeycomb_block'), stack(b + '_wool', a + '_wool'), stack('dried_kelp_block', 'potted_cactus')],
        'office': [counter('quartz', 'potted_bamboo'), seat('dark_oak'), screen, counter('birch', 'light_weighted_pressure_plate'), stack('bookshelf', 'bookshelf'), screen, seat('polished_blackstone'), stack('potted_azalea_bush'), art(a, 'quartz'), stack('white_glazed_terracotta', 'flower_pot')],
        'lounge': [seat('prismarine_brick'), seat('prismarine_brick'), counter('quartz', 'potted_flowering_azalea_bush'), screen, seat('purpur'), seat('purpur'), stack('light_blue_glazed_terracotta', 'potted_bamboo'), stack('jukebox', 'candle'), art(a, 'quartz')],
        'bath': [stack('water_cauldron'), counter('quartz', 'candle'), stack('light_blue_glazed_terracotta', 'potted_bamboo'), stack('water_cauldron'), counter('quartz', 'potted_flowering_azalea_bush'), stack('cyan_glazed_terracotta')],
        'shrine': [stack('red_concrete', 'candle'), stack('decorated_pot'), art('white', 'dark_oak'), stack('chiseled_deepslate', 'soul_lantern'), stack('bamboo_mosaic', 'potted_cherry_sapling'), seat('mangrove'), art('red', 'dark_oak')],
        'music': [stack('note_block'), stack('jukebox'), seat('purpur'), stack('note_block', 'potted_allium'), art('purple', 'purpur'), stack('bookshelf', 'amethyst_block'), machine('lectern'), seat('quartz')],
        'lab': [stack('brewing_stand'), stack('water_cauldron'), counter('waxed_cut_copper', 'amethyst_cluster'), stack('daylight_detector'), stack('waxed_copper_bulb', 'lightning_rod'), machine('lectern'), stack('cartography_table'), stack('tinted_glass', 'sea_pickle'), stack('bookshelf', 'waxed_exposed_copper')],
    }[kind]


def a_c(st, i): return st.colors[-i] + '_carpet'


def room(m, x1, z1, x2, z2, y, h, kind, st, avoid=(), seed=0, loot=()):
    """Furnishes the walls of a room, puts a rug and a table or a second row in the middle and hangs a light."""
    cells = [(x, z1, 'south') for x in range(x1, x2 + 1)] + [(x2, z, 'west') for z in range(z1 + 1, z2)] + [(x, z2, 'north') for x in range(x2, x1 - 1, -1)] + [(x1, z, 'east') for z in range(z2 - 1, z1, -1)]
    cells = [c for c in cells if (c[0], c[1]) not in avoid]
    things = furniture(kind, st)
    for i, k in enumerate(loot):
        x, z, f = cells[int((i + .5) * len(cells) / len(loot) + seed) % len(cells)]
        m.set(x, y, z, k, facing=f if k == 'chest' else 'up'); m.set(x, y + 1, z, 'air')
        cells.remove((x, z, f))
    for i, (x, z, f) in enumerate(cells):
        if m.get(x, y, z) or hash01(x, y, z, seed) < .16: continue
        things[(i + seed * 3) % len(things)](m, x, y, z, f)
        for q in range(y, y + 3):
            if m.get(x, q, z) and q >= y + h: m.set(x, q, z, st.floor if isinstance(st.floor, str) else st.floor[0])
    cx, cz = (x1 + x2) // 2, (z1 + z2) // 2
    a, b = st.colors[0], st.colors[-1]
    if x2 - x1 >= 4 and z2 - z1 >= 4:
        for x in range(x1 + 1, x2):
            for z in range(z1 + 1, z2):
                if m.get(x, y, z) is None and (x, z) not in avoid: m.set(x, y, z, (a if (x - cx) % 2 == (z - cz) % 2 else b) + '_carpet')
        if kind in ('living', 'kitchen', 'lounge', 'office', 'store', 'shrine', 'music', 'lab'):
            m.set(cx, y, cz, st.wood + '_fence'); m.set(cx, y + 1, cz, st.wood + '_pressure_plate')
            for f, (dx, dz) in DIRS.items():
                if (cx + dx, cz + dz) not in avoid and m.get(cx + dx, y, cz + dz) in (None, a + '_carpet', b + '_carpet') and hash01(dx, dz, seed) > .2: m.set(cx + dx, y, cz + dz, st.wood + '_stairs', facing=f)
    if x2 - x1 >= 7 and z2 - z1 >= 7:  # big rooms get groups in the middle as well
        for i, (sx, sz) in enumerate(((-1, -1), (1, -1), (1, 1), (-1, 1))):
            x, z = cx + 2 * sx + (sx if x2 - x1 >= 9 else 0), cz + 2 * sz + (sz if z2 - z1 >= 9 else 0)
            if (x, z) in avoid or (x, z + sz) in avoid: continue
            for q, a, f in ((0, z, 'south' if sz < 0 else 'north'), (1, z + sz, 'north' if sz < 0 else 'south')):
                if x1 < x < x2 and z1 < a < z2 and m.get(x, y, a) in (None, a_c(st, 0), a_c(st, 1)): m.set(x, y, a, 'air'); things[(i * 2 + q + seed) % len(things)](m, x, y, a, f)
    if m.get(cx, y + h, cz): m.set(cx, y + h - 1, cz, st.light, hanging='true') if 'lantern' in st.light else m.set(cx, y + h, cz, st.light)


# ---- street props ----


def stall(a, b, wood, goods):
    """A market stall, 5 wide."""
    m = Map()
    for z in (0, 4):
        for x in (0, 3): m.box(x, 1, z, x, 3, z, wood + '_fence')
    for x in range(-1, 5):
        for z in range(-1, 6): m.set(x, 4 + (x > 0) , z, (a if z % 2 else b) + '_wool') if x < 4 else None
    for z in range(1, 4): m.set(0, 1, z, wood + '_stairs', facing='east', half='top'); m.set(0, 2, z, goods[z % len(goods)]); m.set(3, 1, z, goods[(z + 1) % len(goods)])
    m.set(2, 4, 2, 'lantern', hanging='true')
    return m


def well(stone, wood, roof):
    m = Map()
    for x in range(-2, 3):
        for z in range(-2, 3):
            if max(abs(x), abs(z)) == 2 and abs(x) + abs(z) < 4: m.set(x, 0, z, stone); m.set(x, 1, z, stone + '_wall' if stone.endswith(('cobblestone', 'blackstone', 'granite', 'diorite')) else stone)
            elif abs(x) + abs(z) < 4: m.set(x, 0, z, 'water'); m.set(x, -1, z, stone)
    for x in (-2, 2): m.box(x, 2, 0, x, 3, 0, wood + '_fence')
    hip(m, -3, -2, 3, 2, 4, roof)
    m.set(0, 4, 0, wood + '_planks'); m.set(0, 3, 0, 'iron_chain', axis='y'); m.set(0, 2, 0, 'lantern', hanging='true')
    return m


def under(m, share, seed, lights=('lantern',), roots=('hanging_roots', 'cave_vines'), high=60):
    """Chains with lanterns and roots below the islands."""
    low = {}
    for x, y, z in m.b: low[x, z] = min(y, low.get((x, z), 999))
    for (x, z), y in sorted(low.items()):
        v = hash01(x, z, seed)
        if v > share or any(t in m.get(x, y, z) for t in THIN) or y > high: continue
        if v < share * .22:
            n = 1 + int(hash01(z, x, seed) * 4)
            for q in range(1, n + 1): m.set(x, y - q, z, 'iron_chain', axis='y')
            m.set(x, y - n - 1, z, lights[int(hash01(x, z, 4) * len(lights))], hanging='true')
        else:
            k = roots[int(hash01(x, z, 5) * len(roots))]
            if k == 'cave_vines':
                n = 1 + int(hash01(z, x, 6) * 4)
                for q in range(1, n): m.set(x, y - q, z, 'cave_vines_plant', berries='true' if q % 2 else 'false')
                m.set(x, y - n, z, 'cave_vines', berries='true')
            elif k == 'pointed_dripstone': m.set(x, y - 1, z, k, vertical_direction='down', thickness='tip')
            else: m.set(x, y - 1, z, k)


def path(m, land, a, b, width, mat, seed=0):
    """Paves a slightly winding way over the land."""
    n = int(math.dist(a, b) * 3) + 1
    for i in range(n + 1):
        t = i / n
        x, z = a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t
        s = 1.3 * math.sin(t * math.pi * 2 + seed) * (1 if seed else 0)
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                p = (round(x + s) + dx, round(z + s) + dz)
                if math.hypot(dx, dz) <= width and p in land: m.set(p[0], land[p], p[1], pick(mat, p[0], land[p], p[1]))


def fit(m, cells, y, h, kind, st, seed=1, loot=(), avoid=(), share=.75):
    """Furnishes a room of any shape: pieces along the walls, carpet between them and a light. cells: its free floor."""
    cells = set(cells)
    edge = []
    for x, z in cells:
        if (x, z) in avoid: continue
        f = next((f for f, (dx, dz) in DIRS.items() if (x - dx, z - dz) not in cells), None)
        if f: edge.append((x, z, f))
    if not edge: return
    cx, cz = sum(c[0] for c in cells) / len(cells), sum(c[1] for c in cells) / len(cells)
    edge.sort(key=lambda c: (math.atan2(c[1] - cz, c[0] - cx), c))
    for i, k in enumerate(loot):
        x, z, f = edge.pop(int((i + .5) * len(edge) / len(loot) + seed) % len(edge))
        m.set(x, y, z, k, facing=f if k == 'chest' else 'up')
        avoid = set(avoid) | {(x, z)}
    things = furniture(kind, st)
    for i, (x, z, f) in enumerate(edge):
        if m.get(x, y, z) is None and hash01(x, y, z, seed) < share: things[(i + seed) % len(things)](m, x, y, z, f)
    for x, z in cells:
        for q in range(y + h, y + h + 2):
            if m.get(x, q, z) in ('bookshelf', 'chiseled_bookshelf'): m.set(x, q, z, 'air')
        if m.get(x, y, z) is None and (x, z) not in avoid and all((x + dx, z + dz) in cells for dx, dz in DIRS.values()): m.set(x, y, z, st.colors[int(math.hypot(x - cx, z - cz)) // 2 % 2 - 1] + '_carpet')
    x, z = min(cells - set(avoid) or cells, key=lambda c: (math.hypot(c[0] - cx, c[1] - cz), c))
    if m.get(x, y + h, z): m.set(x, y + h - 1, z, st.light, hanging='true') if 'lantern' in st.light and 'sea' not in st.light else m.set(x, y + h, z, st.light)


def full(kind):
    """The whole block that belongs to a kind of stairs."""
    if not isinstance(kind, str): return kind
    return kind + 's' if kind.endswith(('brick', 'tile')) else kind + '_planks' if kind in ('oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'mangrove', 'cherry', 'pale_oak', 'crimson', 'warped') else 'quartz_block' if kind == 'quartz' else 'purpur_block' if kind == 'purpur' else kind


# ---- small things that fill the ground: each draws itself around 0, 0 with the ground at y 0 ----
def logs(m):
    for z in (-1, 0, 1): m.set(0, 1, z, 'stripped_oak_log', axis='x'); m.set(1, 1, z, 'spruce_log', axis='x')
    m.set(0, 2, 0, 'spruce_log', axis='x'); m.set(1, 2, 0, 'stripped_oak_log', axis='x')
def camp(m):
    m.set(0, 1, 0, 'campfire', lit='true')
    for d, (x, z) in DIRS.items(): m.set(2 * x, 1, 2 * z, 'spruce_stairs', facing=d) if d != 'west' else m.set(-2, 1, 0, 'stripped_oak_log', axis='z')
def garden(kinds, rim='spruce_trapdoor'):
    def make(m):
        for x in (-1, 0, 1):
            for z in (-1, 0, 1): m.set(x, 0, z, 'moss_block'); m.set(x, 1, z, kinds[(x * 2 + z + 3) % len(kinds)])
        for k in (-1, 0, 1): m.set(-2, 1, k, rim, facing='west', open='true', half='bottom'); m.set(2, 1, k, rim, facing='east', open='true', half='bottom'); m.set(k, 1, -2, rim, facing='north', open='true', half='bottom'); m.set(k, 1, 2, rim, facing='south', open='true', half='bottom')
    return make
def bush(*k):
    def make(m): m.set(0, 1, 0, k[0]); m.set(1, 1, 0, k[-1]); m.set(0, 1, 1, k[-1]); m.set(0, 2, 0, k[0])
    return make
def drums(m): m.set(0, 1, 0, 'red_terracotta'); m.set(0, 2, 0, 'white_carpet'); m.set(1, 1, 1, 'orange_terracotta'); m.set(1, 2, 1, 'yellow_carpet'); m.set(-1, 1, 1, 'brown_terracotta'); m.set(-1, 2, 1, 'orange_carpet')
def cannon(m): m.set(0, 1, 0, 'dark_oak_stairs', facing='west', half='bottom'); m.set(-1, 1, 0, 'coal_block'); m.set(-2, 1, 0, 'polished_blackstone'); m.set(1, 1, 0, 'dark_oak_slab', type='bottom'); m.set(0, 1, 1, 'dark_oak_trapdoor', facing='south', open='true', half='bottom'); m.set(0, 1, -1, 'dark_oak_trapdoor', facing='north', open='true', half='bottom'); m.set(1, 1, 2, 'polished_blackstone_slab', type='bottom')
def boat(kind):
    def make(m):
        for x in (-2, -1, 0, 1): m.set(x, 1, 0, kind + '_slab', type='bottom'); m.set(x, 1, -1, kind + '_stairs', facing='north'); m.set(x, 1, 1, kind + '_stairs', facing='south')
        m.set(-3, 1, 0, kind + '_stairs', facing='west'); m.set(2, 1, 0, kind + '_stairs', facing='east')
    return make


# ---- detail: relief, greenery and props that look for a free place themselves ----
def scatter(m, g, props, n, seed, on=('grass_block', 'moss_block'), gap=1, within=None, out=None):
    """Puts up to n props on level, free ground, away from the starts and from everything that already stands there."""
    done, made = 0, {}
    spots = []
    for x, z in sorted(g, key=lambda p: (hash01(p[0], p[1], seed), p)):
        if done == n: break
        y, turn = g[x, z], int(hash01(z, x, seed) * 4)
        if m.get(x, y, z) not in on or m.get(x, y + 1, z) or within and not within(x, z): continue
        for k in range(len(props)):
            make = props[(done + k) % len(props)]
            if (make, turn) not in made:
                o, t = Map(), Map()
                make(o); t.stamp(o, 0, 0, turn)
                foot = {(a, c) for a, _, c in t.b}
                made[make, turn] = t, foot, {(a + i, c + j) for a, c in foot for i in range(-gap, gap + 1) for j in range(-gap, gap + 1)}, max(b for _, b, _ in t.b)
            t, foot, near, high = made[make, turn]
            low = [(x + a, z + c) for a, c in foot if g.get((x + a, z + c)) == y - 1]  # on a gentle slope the ground is filled up
            if len(low) > len(foot) / 2 or any(g.get((x + a, z + c)) not in (y, y - 1) or m.get(x + a, g[x + a, z + c], z + c) not in on for a, c in foot): continue
            if any(m.get(a, y, c) for a, c in low): continue
            if any(abs(x + a - i) < 3 and abs(z + c - j) < 3 for a, c in foot for i, _, j in m.seats): continue
            if any((x + a, z + c) in spots for a, c in near) or any(m.get(x + a, y + q, z + c) for a, c in near for q in range(1, high + 2)): continue
            for a, c in low: (out or m).set(a, y, c, m.get(a, y - 1, c))
            (out or m).put(t, x, y, z)
            spots += [(x + a, z + c) for a, c in foot]
            done += 1
            break
    return done


def patches(m, g, kinds, seed, size=3.2, level=.3, on=('grass_block', 'moss_block')):
    """Drifts of one kind of flower each."""
    for (x, z), y in sorted(g.items()):
        if noise(x, 0, z, size, seed) < level or hash01(x, z, seed) < .35 or m.get(x, y, z) not in on or m.get(x, y + 1, z): continue
        k = kinds[int((noise(x, 0, z, size * 3, seed + 1) * .5 + .5) * len(kinds) * .999)]
        if k in TALL: m.set(x, y + 1, z, k, half='lower'); m.set(x, y + 2, z, k, half='upper')
        elif k in ('pink_petals', 'wildflowers'): m.set(x, y + 1, z, k, flower_amount=1 + int(hash01(z, x, 5) * 4), facing=list(DIRS)[int(hash01(x, z, 6) * 4)])
        else: m.set(x, y + 1, z, k)


def fringe(m, g, kinds, seed, level=.05, drop=4):
    """Leaves and turf that spill over the rim in some places."""
    for (x, z), y in sorted(g.items()):
        v = noise(x, 0, z, 4, seed)
        if v < level or m.get(x, y, z) is None: continue
        for i, j in DIRS.values():
            if (x + i, z + j) in g: continue
            for q in range(1 + int((v - level) * drop * 2.2 * hash01(x + i, z + j, seed) + .5)):
                if m.get(x + i, y - q, z + j): break
                m.set(x + i, y - q, z + j, pick(kinds, x + i, y - q, z + j))


def relief(m, mats, mat, high, seed, level=.3):
    """Ledges and ribs on bare cliffs below the height high, so that they are not smooth walls."""
    new = {}
    for (x, y, z), (n, _) in m.b.items():
        if n not in mats or y > high or any(m.get(x, y + q, z) is None for q in (1, 2, 3)): continue
        for i, j in DIRS.values():
            p = (x + i, y, z + j)
            if p in m.b or p in m.cuts: continue
            if noise(p[0], y * 2.4, p[2], 6, seed) > level or noise(p[0], y * .3, p[2], 2.6, seed + 1) > level + .12: new[p] = (pick(mat, *p), ())
    m.b.update(new)


def flags(m, a, b, colors, sag=1.5):
    """A rope from a to b with small coloured pennants."""
    n = round(max(abs(b[0] - a[0]), abs(b[2] - a[2])))
    axis = 'x' if abs(b[0] - a[0]) >= abs(b[2] - a[2]) else 'z'
    for i in range(1, n):
        t = i / n
        x, y, z = a[0] + (b[0] - a[0]) * t, round(a[1] + (b[1] - a[1]) * t - sag * 4 * t * (1 - t)), a[2] + (b[2] - a[2]) * t
        m.free(x, y, z, 'iron_chain', axis=axis)
        if i % 2: m.free(x, y - 1, z, colors[i // 2 % len(colors)] + '_stained_glass_pane')


def flap(m, x, y, z, wood, out): m.set(x, y, z, wood + '_trapdoor', facing=out, open='true', half='bottom')
def crate(m, x, y, z, wood, sides=tuple(DIRS)):
    """A box with a lid; it only looks like one, so nobody takes it for loot."""
    m.set(x, y, z, 'stripped_' + wood + '_wood')
    for d in sides: m.get(x + DIRS[d][0], y, z + DIRS[d][1]) or flap(m, x + DIRS[d][0], y, z + DIRS[d][1], wood, d)
def crates(wood='spruce', top='hay_block'):
    def make(m): crate(m, 0, 1, 0, wood, ('west', 'north')); crate(m, 1, 1, 0, wood, ('east',)); m.set(0, 1, 1, top); m.set(1, 1, 1, 'decorated_pot'); m.set(0, 2, 0, wood + '_slab', type='bottom')
    return make
def rock(*k):
    def make(m): m.ball(0, 1, 0, 1.6, 1.3, 1.4, list(k), lambda x, y, z: y > 0); m.set(1, 1, 1, k[-1] + '_slab' if k[-1] in ('andesite', 'mossy_cobblestone', 'cobblestone', 'stone', 'granite') else k[-1]); m.set(-2, 1, 0, k[0])
    return make
def pebbles(kind):
    def make(m): m.set(0, 1, 0, kind); m.stairs(1, 1, 0, kind, 'west'); m.slab(0, 1, 1, kind); m.slab(-1, 1, -1, kind)
    return make
def trunk(wood, cap='brown_mushroom'):
    """A fallen trunk with moss and a stump beside it."""
    def make(m):
        for x in range(-2, 3): m.set(x, 1, 0, wood + '_log', axis='x'); x % 2 and m.set(x, 2, 0, 'moss_carpet')
        m.set(0, 2, 0, cap); m.set(3, 1, 0, 'stripped_' + wood + '_log', axis='x'); m.set(1, 1, 1, wood + '_log', axis='z'); m.set(-4, 1, 1, wood + '_wood'); m.set(-4, 2, 1, 'moss_carpet')
    return make
def stump(wood, cap='red_mushroom'):
    def make(m):
        m.set(0, 1, 0, 'stripped_' + wood + '_log', axis='y'); m.set(0, 2, 0, cap)
        for d, (x, z) in DIRS.items(): m.set(x, 1, z, wood + '_stairs', facing=BACK[d]) if d != 'south' else m.slab(x, 1, z, wood)
    return make
def lamp(wood, light='lantern'):
    """A post with an arm that a light hangs from."""
    def make(m): m.set(0, 1, 0, 'stripped_' + wood + '_log', axis='y'); m.box(0, 2, 0, 0, 4, 0, wood + '_fence'); m.set(-1, 4, 0, wood + '_fence'); m.set(-1, 3, 0, light, hanging='true'); m.slab(0, 5, 0, wood); flap(m, 1, 1, 0, wood, 'east')
    return make
def signpost(wood):
    def make(m): m.box(0, 1, 0, 0, 3, 0, wood + '_fence'); m.set(0, 4, 0, wood + '_planks'); flap(m, -1, 4, 0, wood, 'west'); flap(m, 0, 4, 1, wood, 'south'); m.set(0, 5, 0, 'lantern', hanging='false'); m.slab(1, 1, 0, 'mossy_cobblestone')
    return make
def bench(wood):
    def make(m):
        for z in (0, 1): m.set(0, 1, z, wood + '_stairs', facing='east')
        flap(m, 0, 1, -1, wood, 'north'); flap(m, 0, 1, 2, wood, 'south')
    return make
def railing(wood, light='lantern'):
    def make(m): [m.set(0, 1, z, wood + '_fence') for z in range(-2, 3)]; m.set(0, 1, -2, wood + '_log', axis='y'); m.set(0, 1, 2, wood + '_log', axis='y'); m.set(0, 2, 2, light, hanging='false'); m.slab(0, 2, -2, wood)
    return make
def cart(wood, *load):
    def make(m):
        for x in (0, 1, 2): m.slab(x, 1, 0, wood, 'top'); m.slab(x, 1, 1, wood, 'top'); m.set(x, 2, x % 2, load[x % len(load)])
        for z, d in ((-1, 'north'), (2, 'south')): m.set(1, 1, z, 'dark_oak_trapdoor', facing=d, open='true', half='bottom')
        for z in (0, 1): m.set(-1, 1, z, wood + '_fence')
    return make
def leafball(*leaves):
    """A clipped tree in a box."""
    def make(m):
        m.set(0, 1, 0, 'rooted_dirt'); m.box(0, 2, 0, 0, 3, 0, 'oak_fence'); m.ball(0, 4.5, 0, 1.5, 1.6, 1.5, list(leaves))
        for d, (x, z) in DIRS.items(): flap(m, x, 1, z, 'spruce', d)
    return make
def hive(m): m.box(0, 1, 0, 0, 2, 0, 'oak_fence'); m.set(0, 3, 0, 'beehive', facing='west'); m.slab(0, 4, 0, 'spruce'); m.set(0, 1, 1, 'honeycomb_block'); m.slab(0, 2, 1, 'oak')
def toadstools(m):
    for x, z, h, k in ((0, 0, 3, 'red'), (2, 1, 1, 'brown'), (-1, 2, 1, 'red')):
        m.box(x, 1, z, x, h, z, 'mushroom_stem'); m.set(x, h + 1, z, k + '_mushroom_block')
        if h > 1: [m.set(x + i, h + 1, z + j, k + '_mushroom_block') for i, j in DIRS.values()]
def dripleaves(m):
    for x, z, h in ((0, 0, 3), (1, 1, 2), (-1, 1, 1)):
        for q in range(1, h): m.set(x, q, z, 'big_dripleaf_stem', facing='west')
        m.set(x, h, z, 'big_dripleaf', facing='west', tilt='none')
def canes(m):
    for i, (x, z, h) in enumerate(((0, 0, 7), (1, 0, 5), (0, 1, 6), (-1, 1, 4), (1, 2, 5))):
        for q in range(1, h + 1): m.set(x, q, z, 'bamboo', age=1, stage=0, leaves='large' if q > h - 2 else 'small' if q == h - 2 else 'none')
def idol(m):
    """The head of a forgotten god, half sunk into the ground."""
    m.box(0, 1, -1, 1, 4, 1, ['mossy_stone_bricks', 'stone_bricks', 'mossy_cobblestone']); m.set(-1, 1, 0, 'mossy_stone_brick_stairs', facing='east', half='top'); m.set(-1, 2, 0, 'stone_brick_wall')
    for z in (-1, 1): m.set(0, 3, z, 'chiseled_stone_bricks'); m.set(-1, 3, z, 'polished_blackstone_button', face='wall', facing='west', powered='false'); m.set(0, 5, z, 'mossy_stone_brick_stairs', facing='east'); m.set(0, 2, 2 * z, 'stone_brick_stairs', facing='north' if z > 0 else 'south', half='top')
    m.set(-1, 4, 0, 'mossy_stone_brick_slab', type='bottom'); m.set(0, 5, 0, 'chiseled_stone_bricks'); m.set(0, 6, 0, 'mossy_stone_brick_slab', type='bottom'); m.set(1, 5, 0, 'moss_carpet')
def ruin(h, *k):
    """A broken column; its upper half lies beside it."""
    def make(m):
        m.box(0, 1, 0, 0, h, 0, k[0]); m.set(0, h + 1, 0, k[1] + '_slab', type='bottom')
        for d, (x, z) in DIRS.items(): m.set(x, 1, z, k[1] + '_stairs', facing=BACK[d])
        for z in (0, 1): m.set(3, 1, z, k[0])
        m.set(3, 1, 2, k[1] + '_stairs', facing='north'); m.slab(2, 1, 1, k[1])
    return make
def cairn(m): m.box(0, 1, 0, 1, 1, 1, ['cobblestone', 'mossy_cobblestone', 'andesite']); m.set(0, 2, 0, 'andesite'); m.slab(1, 2, 1, 'cobblestone'); m.set(0, 3, 0, 'cobblestone_wall'); m.stairs(-1, 1, 0, 'cobblestone', 'east'); m.slab(2, 1, 1, 'andesite')
def rack(m):
    """Hay for the goats, with a trough."""
    for z in (0, 3): m.box(0, 1, z, 0, 2, z, 'spruce_fence')
    for z in (1, 2): m.set(0, 1, z, 'hay_block', axis='x'); m.set(0, 2, z, 'spruce_trapdoor', facing='west', open='false', half='bottom')
    m.set(-2, 1, 1, 'water_cauldron', level=3); m.set(-2, 1, 2, 'spruce_stairs', facing='east', half='top')
def burrow(m):
    m.ball(1, .6, 0, 2.4, 2.1, 2.3, ['coarse_dirt', 'grass_block', 'moss_block'], lambda x, y, z: y > 0)
    m.set(-1, 1, 0, 'air'); m.set(0, 1, 0, 'black_terracotta'); m.set(-1, 2, 0, 'spruce_slab', type='bottom'); m.set(-1, 1, -1, 'mossy_cobblestone'); m.set(-1, 1, 1, 'spruce_log', axis='y')
def cub(m):
    """A small fox that sits and looks west."""
    m.set(0, 1, 0, 'orange_terracotta'); m.set(1, 1, 0, 'orange_terracotta'); m.set(0, 2, 0, 'orange_concrete'); m.set(-1, 2, 0, 'smooth_quartz_slab', type='bottom'); m.set(0, 1, 1, 'black_terracotta'); m.set(2, 1, 0, 'acacia_slab', type='bottom'); m.set(3, 1, 0, 'smooth_quartz_slab', type='bottom')
    for z in (-1, 1): m.set(0, 2, z, 'polished_blackstone_button', face='wall', facing='north' if z < 0 else 'south', powered='false')
    m.set(0, 3, 0, 'acacia_trapdoor', facing='west', open='true', half='bottom')
def tent(color, wood='spruce'):
    """A small ridge tent."""
    def make(m):
        for x in range(0, 4):
            m.set(x, 1, -1, color + '_wool'); m.set(x, 1, 1, color + '_wool'); m.set(x, 2, 0, color + '_wool'); m.set(x, 2, -1, wood + '_slab', type='bottom'); m.set(x, 2, 1, wood + '_slab', type='bottom')
        m.set(3, 1, 0, color + '_wool'); m.set(1, 1, 0, 'white_carpet'); m.set(2, 1, 0, color + '_carpet'); m.set(-1, 1, 0, wood + '_fence'); m.set(-1, 2, 0, 'lantern', hanging='false')
    return make
def car(paint, along=5):
    def make(m):
        for x in range(0, along):
            for z in (0, 1, 2): m.set(x, 1, z, paint if z == 1 or x not in (1, along - 2) else 'black_concrete')
        for x in range(1, along - 1):
            for z in (0, 1, 2): m.set(x, 2, z, 'tinted_glass')
        for z in (0, 2): m.set(-1, 1, z, 'polished_blackstone_button', face='wall', facing='west', powered='false'); m.set(along, 1, z, 'crimson_button', face='wall', facing='east', powered='false')
        m.set(0, 2, 1, 'smooth_stone_slab', type='bottom'); m.set(along - 1, 2, 1, 'smooth_stone_slab', type='bottom')
        for x in range(1, along - 1): m.set(x, 3, 1, 'smooth_stone_slab', type='bottom')
    return make
def parasol(a, b):
    """A cafe table under a parasol with two chairs."""
    def make(m):
        m.box(0, 1, 0, 0, 3, 0, 'birch_fence'); m.slab(0, 5, 0, 'smooth_quartz')
        for x in (-1, 0, 1):
            for z in (-1, 0, 1): (x or z) and m.slab(x, 4, z, a if (x + z) % 2 else b)
        m.set(0, 1, 1, 'smooth_quartz_slab', type='top'); m.set(0, 2, 1, 'flower_pot'); m.stairs(-1, 1, 1, 'birch', 'west'); m.stairs(1, 1, 1, 'birch', 'east')
        m.set(0, 4, 0, 'smooth_quartz')
    return make
def lounger(m): m.stairs(0, 1, 0, 'smooth_quartz', 'east'); m.slab(-1, 1, 0, 'smooth_quartz'); m.slab(-2, 1, 0, 'smooth_quartz'); m.stairs(0, 1, 2, 'smooth_quartz', 'east'); m.slab(-1, 1, 2, 'smooth_quartz'); m.slab(-2, 1, 2, 'smooth_quartz'); m.set(0, 1, 1, 'birch_planks'); m.set(0, 2, 1, 'potted_bamboo')
def planter(*plants):
    """A stone box with greenery and a light at each end."""
    def make(m):
        for z in range(-1, 2):
            m.set(0, 1, z, 'grass_block'); m.set(0, 2, z, plants[(z + 1) % len(plants)])
            m.set(-1, 1, z, 'smooth_quartz_stairs', facing='east'); m.set(1, 1, z, 'smooth_quartz_stairs', facing='west')
        for z in (-2, 2): m.set(0, 1, z, 'sea_lantern'); m.slab(0, 2, z, 'smooth_stone')
    return make
def sculpture(m):
    """Two copper rings on a plinth."""
    m.box(0, 1, 0, 0, 2, 0, 'polished_deepslate')
    for d, (x, z) in DIRS.items(): m.set(x, 1, z, 'polished_deepslate_stairs', facing=BACK[d])
    for i in range(24): w = i * math.pi / 12; m.set(0, 5 + 2.2 * math.sin(w), 2.2 * math.cos(w), 'waxed_copper_block'); m.set(1.3 * math.cos(w), 5 + 1.3 * math.sin(w), 0, 'waxed_oxidized_cut_copper')
def kiosk(cloth, *goods):
    def make(m):
        for z in (-1, 0, 1): m.set(-1, 1, z, 'smooth_quartz'); m.set(1, 1, z, 'smooth_quartz'); m.set(1, 2, z, 'bookshelf'); m.set(1, 3, z, 'white_concrete')
        m.set(-1, 2, -1, goods[0]); m.set(-1, 2, 1, goods[-1])
        for x in (-1, 1):
            for z in (-2, 2): m.box(x, 1, z, x, 3, z, 'birch_fence')
        for x in range(-2, 3):
            for z in range(-2, 3): m.set(x, 4, z, (cloth if z % 2 else 'white') + '_concrete') if abs(x) < 2 else m.set(x, 4, z, 'smooth_quartz_slab', type='bottom') if x < 0 else None
        m.set(0, 3, 0, 'lantern', hanging='true')
    return make
def tiki(m):
    """A beach shelter with a roof of palm leaves."""
    for x in (-1, 2):
        for z in (-1, 2): m.box(x, 1, z, x, 3, z, 'stripped_jungle_log')
    for x in range(-2, 4):
        for z in range(-2, 4): m.set(x, 4, z, 'bamboo_mosaic_slab' if (x + z) % 2 else 'jungle_slab', type='bottom')
    m.box(-1, 5, -1, 2, 5, 2, 'bamboo_mosaic_slab', type='bottom'); m.box(0, 4, 0, 1, 4, 1, 'bamboo_planks'); m.set(0, 3, 0, 'lantern', hanging='true')
    m.set(2, 1, 0, 'jungle_stairs', facing='west', half='top'); m.set(2, 1, 1, 'jungle_stairs', facing='west', half='top'); m.set(2, 2, 1, 'melon'); m.set(0, 1, 1, 'jungle_stairs', facing='west'); m.set(1, 1, -1, 'jungle_fence')
def castle(m):
    """A sand castle."""
    for x in (0, 2):
        for z in (0, 2): m.set(x, 1, z, 'smooth_sandstone'); m.set(x, 2, z, 'sandstone_wall')
    m.set(1, 1, 0, 'sandstone_slab', type='bottom'); m.set(1, 1, 2, 'sandstone_slab', type='bottom'); m.set(2, 1, 1, 'sandstone_slab', type='bottom'); m.set(1, 1, 1, 'cut_sandstone'); m.set(1, 2, 1, 'smooth_sandstone_slab', type='bottom')
def crab(m):
    m.set(0, 1, 0, 'red_terracotta')
    for z in (-1, 1): m.set(0, 1, z, 'mangrove_slab', type='bottom'); m.set(-1, 1, z * 2, 'mangrove_stairs', facing='east'); m.set(0, 1, 2 * z, 'mangrove_slab', type='bottom'); m.set(1, 1, z, 'mangrove_trapdoor', facing='east', open='false', half='bottom')
    m.set(-1, 1, 0, 'polished_blackstone_button', face='wall', facing='west', powered='false')
def nets(m):
    """Fishing nets that dry on a frame."""
    for z in (0, 4): m.box(0, 1, z, 0, 3, z, 'stripped_spruce_log')
    m.box(0, 4, 0, 0, 4, 4, 'spruce_slab', type='bottom'); m.box(0, 2, 1, 0, 3, 3, 'iron_bars'); m.set(0, 1, 2, 'iron_bars'); m.set(1, 1, 1, 'dried_kelp_block'); m.set(1, 1, 3, 'composter')
def torch(m): m.box(0, 1, 0, 0, 2, 0, 'stripped_oak_log'); m.set(0, 3, 0, 'campfire', lit='true'); [m.set(x, 3, z, 'oak_trapdoor', facing=d, open='true', half='bottom') for d, (x, z) in DIRS.items()]
def shot(m):
    """A heap of cannonballs and a powder keg."""
    m.set(0, 1, 0, 'polished_blackstone'); m.set(1, 1, 0, 'polished_blackstone'); m.set(0, 1, 1, 'polished_blackstone'); m.slab(1, 1, 1, 'polished_blackstone'); m.slab(0, 2, 0, 'polished_blackstone'); m.set(-1, 1, 0, 'composter')
def mess(m):
    """A table with stools."""
    for z in (0, 1, 2): m.set(0, 1, z, 'spruce_stairs' if z != 1 else 'spruce_slab', **(dict(facing='south' if z == 0 else 'north', half='top') if z != 1 else {'type': 'top'}))
    m.set(0, 2, 0, 'candle', lit='true', candles=3); m.set(0, 2, 2, 'flower_pot'); m.set(0, 2, 1, 'cake')
    for z in (0, 2): m.set(-1, 1, z, 'oak_stairs', facing='west'); m.set(1, 1, z, 'oak_stairs', facing='east')
def ropes(m): m.set(0, 1, 0, 'stripped_oak_log', axis='y'); m.set(0, 2, 0, 'brown_carpet'); [m.set(x, 1, z, 'spruce_trapdoor', facing=d, open='false', half='bottom') for d, (x, z) in DIRS.items()]
def pots(m): m.set(0, 1, 0, 'decorated_pot'); m.set(1, 1, 0, 'red_terracotta'); m.set(1, 2, 0, 'orange_carpet'); m.set(0, 1, 1, 'decorated_pot'); m.set(-1, 1, 1, 'flower_pot'); m.set(1, 1, 1, 'brown_terracotta'); m.set(1, 2, 1, 'potted_fern')
def spears(m):
    for z in (0, 3): m.box(0, 1, z, 0, 2, z, 'spruce_log')
    m.box(0, 2, 1, 0, 2, 2, 'spruce_fence')
    for z in (1, 2): m.set(1, 1, z, 'spruce_fence'); m.set(1, 2, z, 'spruce_fence'); m.set(1, 3, z, 'lightning_rod', facing='up')
    m.set(-1, 2, 0, 'orange_wall_banner', facing='west'); m.set(-1, 2, 3, 'red_wall_banner', facing='west'); m.set(0, 3, 0, 'skeleton_skull', rotation=12)
def bones(m): m.set(0, 1, 0, 'bone_block', axis='x'); m.set(1, 1, 0, 'bone_block', axis='x'); [(m.set(x, 1, z, 'quartz_stairs', facing='south' if z < 0 else 'north'), m.set(x, 2, z, 'smooth_quartz_slab', type='bottom')) for x in (0, 2) for z in (-1, 1)]; m.set(2, 1, 0, 'bone_block', axis='x'); m.set(-1, 1, 0, 'skeleton_skull', rotation=4)
def weave(a, b):
    """A loom with a half finished blanket."""
    def make(m):
        for z in (0, 3): m.box(0, 1, z, 0, 3, z, 'stripped_spruce_log')
        m.box(0, 4, 0, 0, 4, 3, 'spruce_slab', type='bottom'); m.box(0, 2, 1, 0, 3, 2, lambda x, y, z: (a if (y + z) % 2 else b) + '_wool'); m.set(1, 1, 1, 'loom', facing='west'); m.set(1, 1, 2, a + '_carpet'); m.set(-1, 1, 2, 'spruce_stairs', facing='west')
    return make
def statue(m):
    """A muse who holds up a light."""
    m.set(0, 1, 0, 'chiseled_stone_bricks')
    for d, (x, z) in DIRS.items(): m.set(x, 1, z, 'stone_brick_stairs', facing=BACK[d])
    m.set(0, 2, 0, 'smooth_quartz'); m.set(0, 3, 0, 'quartz_pillar', axis='y'); m.set(0, 4, 0, 'chiseled_quartz_block'); m.set(0, 5, 0, 'smooth_quartz_slab', type='bottom')
    m.set(0, 3, -1, 'quartz_stairs', facing='south', half='top'); m.set(0, 3, 1, 'smooth_quartz_slab', type='top'); m.set(0, 4, 1, 'end_rod', facing='up')
def pergola(m):
    """An arch of climbing flowers over the way."""
    for z in (-2, 2):
        for x in (0, 2): m.box(x, 1, z, x, 3, z, 'spruce_fence'); m.set(x, 1, z, 'stone_bricks')
        m.set(1, 1, z, 'azalea_leaves'); m.set(1, 2, z, 'flowering_azalea_leaves')
    for x in (0, 2): m.box(x, 4, -3, x, 4, 3, 'stripped_spruce_log', axis='z')
    for z in range(-3, 4): m.set(1, 4, z, 'spruce_slab', type='top') if z % 2 else m.set(1, 4, z, pick(['flowering_azalea_leaves', 'azalea_leaves'], z, 0, 1)); hash01(z, 3) < .5 and m.set(z % 2 * 2, 5, z, 'flowering_azalea_leaves')
def basin(m):
    """A bird bath."""
    m.set(0, 1, 0, 'stone_brick_wall'); m.set(0, 2, 0, 'water_cauldron', level=3); [m.set(x, 1, z, 'stone_brick_slab', type='bottom') for x, z in DIRS.values()]
def glowstone(m): m.set(0, 1, 0, 'chiseled_stone_bricks'); m.box(0, 2, 0, 0, 3, 0, 'stone_brick_wall'); m.set(0, 4, 0, 'pearlescent_froglight', axis='y'); m.slab(0, 5, 0, 'stone_brick'); [m.set(x, 4, z, 'spruce_trapdoor', facing=d, open='true', half='bottom') for d, (x, z) in DIRS.items()]
