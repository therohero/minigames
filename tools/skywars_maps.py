"""Builds the SkyWars maps from scratch as structure files: python3 tools/skywars_maps.py <out dir> [map...]

Every map has its own layout around one big idea, 8 equal starts and a middle with a landmark. The parts are drawn at their
place in the +x part of the map and then copied around the centre."""
import gzip, math, os, struct, sys
from mapkit import *


def octo(m, one, swaps=({},)):
    """Copies a part to all 8 places, mirrored in turns."""
    for i in range(8): m.stamp(one, 0, 0, i // 2, i % 2 == 1, swaps[i % len(swaps)])


def quad(m, one, swaps=({},)):
    for i in range(4): m.stamp(one, 0, 0, i, False, swaps[i % len(swaps)])


def near(x, z, r): return lambda a, b: math.hypot(a - x, b - z) <= r


# ---- Overgrown: round jungle islands with ponds around a terrace that carries one huge tree ----
def overgrown():
    G = 74
    ROCK = [(1, 'grass_block'), (1, 'dirt'), (2, mix('packed_mud', 3, 'rooted_dirt', 2, 'dirt', 1)), (3, ['dripstone_block', 'light_gray_terracotta', 'dripstone_block', 'packed_mud']),
            (1, ['cyan_terracotta', 'smooth_basalt', 'dripstone_block', 'cyan_terracotta']), (4, ['dripstone_block', 'light_gray_terracotta', 'andesite', 'dripstone_block']), (99, ['andesite', 'mossy_cobblestone', 'tuff', 'light_gray_terracotta'])]
    RUIN = mix('mossy_stone_bricks', 4, 'stone_bricks', 3, 'cracked_stone_bricks', 1, 'mossy_cobblestone', 1)
    GREEN = ['jungle_leaves', 'oak_leaves', 'jungle_leaves', 'azalea_leaves']
    PLANTS = ['short_grass'] * 9 + ['fern'] * 4 + ['large_fern', 'red_tulip', 'orange_tulip', 'azure_bluet', 'bush', 'blue_orchid', 'red_tulip', 'orange_tulip', 'leaf_litter', 'leaf_litter']
    BLOOM = ['blue_orchid', 'orange_tulip', 'fern', 'pink_petals', 'red_tulip', 'large_fern']
    m = Map()

    def pole(o, x, z, h):
        """A dead trunk that climbers wind around."""
        y = o.top(x, z)
        if y is None: return
        o.box(x, y + 1, z, x, y + h, z, 'stripped_jungle_wood' if h % 3 == 0 else 'jungle_wood')
        for q in range(1, h + 1):
            dx, dz = list(DIRS.values())[(q * 2 // 3 + h) % 4]
            o.free(x + dx, y + q, z + dz, pick(GREEN, x, q, z))
            if hash01(x, q, z) < .3: o.free(x - dx, y + q, z - dz, 'jungle_leaves')
            elif hash01(x, q, z) < .75: o.free(x - dx, y + q, z - dz, 'jungle_fence')
        o.free(x, y + h + 1, z, 'jungle_leaves')

    def arch(o, x, z, y, w=5, h=6, broken=1):
        """A gate of a lost temple; it stands across z."""
        for s, k in ((-1, h), (1, h - 2 * broken)):
            a = z + s * (w // 2)
            o.box(x, y, a, x + 1, y + k, a, RUIN); o.box(x, y + 1, a + s, x + 1, y + 1, a + s, RUIN)
            o.set(x, y + 3, a + s, 'mossy_stone_brick_stairs', facing='south' if s < 0 else 'north', half='bottom')
            o.set(x - 1, y + k, a, 'mossy_stone_brick_stairs', facing='east', half='top')
        for a in range(-(w // 2), w // 2 + 1 - broken): o.set(x, y + h + 1, z + a, pick(RUIN, x, y, a)); o.set(x + 1, y + h + 1, z + a, 'mossy_stone_brick_slab', type='bottom')
        o.set(x, y + h + 1, z, 'chiseled_stone_bricks'); o.set(x, y + h + 2, z, 'mossy_cobblestone_wall')
        o.set(x, y + h, z - 1, 'lantern', hanging='true')

    s = Map()
    c = (47, 20)
    hill = lambda x, z, t: max(0, 3.6 - math.hypot(x - 53, z - 28) * .55) + .5 * noise(x, 0, z, 5, 8)
    g = land(s, 17, circle(*c, 13, .12, 3), G, ROCK, 13, .4, .35, 7, hill, 2, c)
    pond(s, g, 45, 21, 3.1, ['packed_mud', 'rooted_dirt', 'mossy_cobblestone', 'light_gray_terracotta', 'packed_mud'])
    paint(s, g, ['rooted_dirt', 'packed_mud', 'mossy_cobblestone', 'coarse_dirt'], way((36, 14), (42, 18), 1.3))
    arch(s, 39, 15, G + 1)
    for x, z, h in ((54, 16, 11), (55, 18, 7), (52, 15, 6), (41, 28, 9), (43, 29, 5), (40, 26, 6), (52, 31, 5)): pole(s, x, z, h)
    boulder(s, g, 50, 12, 1.6, ['mossy_cobblestone', 'andesite']); boulder(s, g, 37, 23, 1.3, ['andesite', 'mossy_cobblestone'])
    s.box(47, G + 1, 25, 49, G + 1, 25, 'jungle_log', axis='x'); s.set(48, G + 2, 25, 'red_mushroom')  # a fallen trunk
    s.chest(43, G + 1, 14, 'west'); s.barrel(49, G + 1, 19); s.barrel(53, s.top(53, 27) + 1, 27)
    clump(s, 56, G + 3, 25, 2.2, GREEN, 4); clump(s, 46, G + 1, 10, 1.7, ['azalea_leaves', 'flowering_azalea_leaves'], 6)
    s.seats.append((51, G + 9, 22))
    scatter(s, g, [idol, trunk('jungle'), dripleaves, canes, ruin(3, 'stone_bricks', 'mossy_stone_brick'), stump('jungle'), toadstools, pebbles('mossy_cobblestone'), lamp('jungle')], 9, 21)
    fringe(s, g, GREEN + ['moss_block'], 31); patches(s, g, BLOOM, 41)
    s.plants(g, .42, PLANTS, 11)
    # stepping stones towards the neighbours
    e = land(s, 4, circle(50, 2, 3.2, .2, 6), G + 1, ROCK, 7, .5, .4, 5, None, 5, (50, 2))
    clump(s, 51, G + 2, 3, 1.3, GREEN, 9); s.plants(e, .5, PLANTS, 4)
    bridge(s, (48, G, 9), (50, G + 1, 4), 'jungle', .8, 2, .15)
    octo(m, s)

    a = Map()
    top = lambda x, z, t: 2.4 * max(0, 1 - ((math.hypot(x, z) - 31) / 3.5) ** 2) * (1 - (z / 18) ** 2) + .6 * noise(x, 0, z, 5, 4)
    g = land(a, 38, arc(28, 13.5, .6, .1, 7), G - 1, ROCK, 14, .45, .35, 7, top, 3)
    paint(a, g, ['mossy_cobblestone', 'rooted_dirt', 'packed_mud', 'andesite'], way((24, -15), (24, 15), 1.4, 1.2))
    # a sunken shrine with columns, the only roof on the ring
    y = G
    a.box(29, y, -3, 34, y, 3, RUIN)
    for x in range(28, 36):
        for z in range(-4, 5): a.box(x, y + 1, z, x, y + 7, z, 'air')
    for x, z, h in ((29, -3, 5), (29, 3, 5), (34, -3, 5), (34, 3, 3)):
        a.box(x, y + 1, z, x, y + h, z, 'stone_bricks'); a.set(x, y + 1, z, 'chiseled_stone_bricks'); h == 5 and a.set(x, y + 5, z, 'chiseled_stone_bricks')
    for x in range(28, 36):
        for z in range(-4, 5):
            if x > 33 and z > 0 or hash01(x, z, 9) < .1: continue
            edge = x in (28, 35) or abs(z) == 4
            if edge: a.set(x, y + 6, z, 'mossy_stone_brick_slab', type='bottom')
            else: a.set(x, y + 6, z, pick(RUIN, x, 6, z)); (x in (29, 34) or abs(z) == 3) or a.set(x, y + 7, z, 'mossy_cobblestone_slab', type='bottom')
    a.box(34, y + 1, -2, 34, y + 3, 1, RUIN); a.set(34, y + 2, 0, 'chiseled_stone_bricks')
    a.set(33, y + 1, 0, 'smithing_table'); a.set(33, y + 1, -1, 'mossy_stone_brick_stairs', facing='east', half='top'); a.set(33, y + 2, -1, 'potted_fern'); a.set(31, y + 5, 0, 'lantern', hanging='true'); a.chest(33, y + 1, 1, 'west')
    a.stairs(28, y, 0, 'mossy_stone_brick', 'east'); a.stairs(28, y, 1, 'mossy_stone_brick', 'east'); a.stairs(28, y, -1, 'mossy_stone_brick', 'east')
    for x, z, h in ((27, 13, 9), (29, 12, 6), (25, 14, 5), (27, -12, 7), (29, -13, 10), (30, 9, 5)): pole(a, x, z, h)
    boulder(a, g, 25, -9, 1.7, ['andesite', 'mossy_cobblestone']); boulder(a, g, 31, 8, 1.4, ['mossy_cobblestone', 'andesite'])
    a.set(26, a.top(26, 9) + 1, 9, 'anvil', facing='north'); a.barrel(28, a.top(28, -9) + 1, -9)
    clump(a, 24, G + 1, 7, 1.7, ['azalea_leaves', 'flowering_azalea_leaves'], 3)
    scatter(a, g, [ruin(4, 'stone_bricks', 'mossy_stone_brick'), dripleaves, trunk('jungle'), idol, canes, pebbles('mossy_cobblestone'), toadstools, stump('jungle'), signpost('jungle')], 10, 22)
    fringe(a, g, GREEN + ['moss_block'], 32); patches(a, g, BLOOM, 42)
    a.plants(g, .42, PLANTS, 5)
    # a small rock on the diagonal carries the way from the ring to the starts
    e = land(a, 4, circle(29, 29, 4.2, .2, 4), G, ROCK, 9, .5, .4, 6, None, 5, (29, 29))
    bent(a, 30, G + 1, 30, 5, (1, 1), 'jungle_log', GREEN, 2.6, 0, 3, 1); a.plants(e, .5, PLANTS, 6); a.barrel(28, G + 1, 28)
    bridge(a, (24, G, 17), (27, G, 26), 'jungle', 1.0, 2, .15); bridge(a, (17, G, 24), (26, G, 27), 'jungle', 1.0, 2, .15); bridge(a, (31, G, 27), (37, G, 21), 'jungle', .6, 2, .25)
    quad(m, a)

    # the terrace: a deck of planks around a garden, with the big tree at its rim
    for x in range(-19, 20):
        for z in range(-19, 20):
            d = math.hypot(x, z)
            if d <= 18.6: m.set(x, G - 1, z, ['jungle_planks', 'stripped_jungle_wood', 'jungle_planks', 'jungle_planks'][int(d) % 4] if d > 14 else 'grass_block'); d > 17.6 and m.set(x, G, z, 'jungle_slab', type='bottom') if hash01(x, z, 4) < .75 else None
            if d <= 14: m.set(x, G - 2, z, 'dirt')
            if d <= 13 - 0: m.set(x, G - 3, z, 'jungle_planks' if d > 11.6 else pick(['rooted_dirt', 'packed_mud', 'dirt'], x, 1, z))
            if d <= 9: m.set(x, G - 4, z, pick(['rooted_dirt', 'packed_mud', 'dripstone_block'], x, 2, z))
            if d <= 5.5: m.set(x, G - 5, z, pick(['dripstone_block', 'packed_mud'], x, 3, z))
            if d <= 14.6 and d > 14: m.set(x, G, z, 'mossy_cobblestone_slab', type='bottom') if hash01(x, z, 8) < .6 else None
    for i in range(16):
        w = i * math.pi / 8
        m.line((18.4 * math.cos(w), G - 2, 18.4 * math.sin(w)), (9 * math.cos(w), G - 7, 9 * math.sin(w)), 'stripped_jungle_wood')
        if i % 2: x, z = round(18 * math.cos(w)), round(18 * math.sin(w)); m.set(x, G, z, 'jungle_fence'); m.set(x, G + 1, z, 'jungle_fence'); m.set(x, G + 2, z, 'lantern', hanging='false')
    m.line((0, G - 5, 0), (0, G - 13, 0), 'jungle_wood', 1.2); m.line((0, G - 11, 0), (2, G - 18, 1), 'mangrove_roots')
    for i in range(7): m.line((0, G - 6, 0), (9 * math.cos(i * .9), G - 11 - i % 3 * 2, 9 * math.sin(i * .9)), 'mangrove_roots' if i % 2 else 'jungle_wood')
    b, t = (11, G, -11), Map()
    pts = [(11, G - 3, -11), (12, G + 4, -12), (12, G + 9, -13), (10, G + 14, -13), (7, G + 18, -11)]
    limb(m, pts[:3], ['jungle_wood', 'stripped_jungle_wood', 'jungle_wood'], 1.9); limb(m, pts[2:], 'jungle_wood', 1.2)
    for i in range(7): m.line((11, G + 3, -11), (11 + 6 * math.cos(i * .9 + .2), G - 1, -11 + 6 * math.sin(i * .9 + .2)), 'jungle_wood', .5)
    for i, (p, e, r) in enumerate((((12, G + 9, -13), (21, G + 13, -9), 5.5), ((12, G + 9, -13), (12, G + 14, -23), 5.8), ((10, G + 14, -13), (1, G + 17, -19), 5), ((10, G + 14, -13), (18, G + 19, -17), 5.5), ((7, G + 18, -11), (3, G + 21, -13), 4.4), ((12, G + 8, -13), (21, G + 11, -19), 4.6))):
        m.line(p, e, 'jungle_wood', .6); clump(m, e[0], e[1] + 1, e[2], r, ['jungle_leaves', 'jungle_leaves', 'oak_leaves', 'jungle_leaves', 'flowering_azalea_leaves'], i, .42)
        m.line(e, (e[0], e[1] - 4 - i % 3, e[2]), 'iron_chain', axis='y'); m.set(e[0], e[1] - 5 - i % 3, e[2], 'lantern', hanging='true'); m.line(e, (e[0], e[1] + 1, e[2]), 'jungle_wood')
    # a lookout in the fork
    for x in range(8, 17):
        for z in range(-17, -8):
            if 2 < math.hypot(x - 12, z + 13) <= 4.4: m.set(x, G + 9, z, 'jungle_planks'); math.hypot(x - 12, z + 13) > 3.6 and hash01(x, z) < .8 and m.set(x, G + 10, z, 'jungle_fence')
    y0 = G
    m.box(9, y0, -9, 9, G + 9, -9, 'jungle_log'); [m.set(8, q, -9, 'ladder', facing='west') for q in range(y0, G + 10)]
    m.set(9, G + 10, -10, 'air'); m.set(8, G + 10, -9, 'air'); m.set(9, G + 10, -9, 'air')
    m.barrel(13, G + 10, -10); m.box(13, G + 9, -10, 13, G + 9, -10, 'jungle_planks')
    # an old sun altar in the garden
    m.disc(-3, G - 1, 3, 3.4, RUIN); m.disc(-3, G, 3, 2.3, 'mossy_stone_brick_slab'); m.set(-3, G, 3, 'chiseled_stone_bricks'); m.set(-3, G + 1, 3, 'enchanting_table')
    for x, z, h in ((-6, 0, 3), (0, 0, 1), (-6, 6, 2), (0, 6, 4)): m.box(x, G, z, x, G + h - 1, z, 'mossy_stone_bricks'); m.set(x, G + h, z, 'mossy_stone_brick_slab' if h < 4 else 'lantern', **({'type': 'bottom'} if h < 4 else {'hanging': 'false'}))
    g = {(x, z): G - 1 for x in range(-13, 14) for z in range(-13, 14) if math.hypot(x, z) < 13.4}
    paint(m, g, ['rooted_dirt', 'coarse_dirt', 'packed_mud'], lambda x, z: noise(x, 0, z, 4, 3) > .33)
    for x, z in ((-8, -6), (6, 8), (-9, 7), (8, 2)): clump(m, x, G, z, 1.5, ['azalea_leaves', 'flowering_azalea_leaves', 'jungle_leaves'], x)
    for x, z, f in ((13, 8, 'west'), (-8, 13, 'north'), (-13, -8, 'east'), (0, -13, 'south')): m.set(x, G - 1, z, 'jungle_planks'); m.chest(x, G, z, f)
    # a thatched roof over the lookout, and a rail along the deck
    for x in range(6, 19):
        for z in range(-19, -6):
            d = math.hypot(x - 12, z + 13)
            if d <= 5.6: m.free(x, G + 13 + (d < 4) + (d < 2.4), z, 'jungle_slab' if (x + z) % 2 else 'bamboo_mosaic_slab', type='bottom')
    for x, z in ((9, -15), (15, -15), (15, -11), (10, -10)): [m.free(x, G + q, z, 'jungle_fence') for q in range(10, 14)]
    m.free(14, G + 10, -12, 'hay_block', axis='y'); m.free(14, G + 11, -12, 'green_carpet'); m.free(14, G + 12, -14, 'lantern', hanging='true')
    for x in range(-19, 20):
        for z in range(-19, 20):
            if 17.6 < math.hypot(x, z) <= 18.6 and min(abs(x), abs(z)) > 3 and noise(x, 0, z, 5, 17) > -.12 and m.get(x, G + 1, z) is None: m.set(x, G, z, 'jungle_fence'); hash01(x, z, 6) < .16 and m.set(x, G + 1, z, 'lantern', hanging='false')
    scatter(m, {(x, z): G - 1 for x in range(-18, 19) for z in range(-18, 19) if 14.6 < math.hypot(x, z) < 17.4 and min(abs(x), abs(z)) > 3}, [crates('jungle', 'hay_block'), bench('jungle'), pots, ropes], 7, 25, ('jungle_planks', 'stripped_jungle_wood'), 0)
    scatter(m, g, [idol, ruin(3, 'stone_bricks', 'mossy_stone_brick'), dripleaves, bench('jungle'), stump('jungle'), toadstools, pebbles('mossy_cobblestone'), trunk('jungle')], 9, 23)
    patches(m, g, BLOOM, 43)
    m.plants(g, .3, PLANTS, 3)
    for i in range(4):  # four wide ways onto the deck, each with a missing piece
        o = Map(); bridge(o, (18, G - 1, 0), (24, G, 0), 'jungle', .4, 3, .2); m.stamp(o, 0, 0, i)
    relief(m, ('andesite', 'tuff', 'light_gray_terracotta', 'dripstone_block', 'packed_mud', 'mossy_cobblestone'), ['mossy_cobblestone', 'dripstone_block', 'andesite', 'packed_mud'], G - 5, 51)
    under(m, .05, 61, ('lantern',), ('hanging_roots', 'cave_vines', 'pointed_dripstone'), G - 8)
    ease(m, {'mossy_cobblestone': 'mossy_cobblestone', 'andesite': 'andesite', 'stone_bricks': 'stone_brick', 'mossy_stone_bricks': 'mossy_stone_brick', 'tuff': 'tuff', 'cracked_stone_bricks': 'stone_brick', 'jungle_wood': 'jungle', 'jungle_planks': 'jungle'}, .6, .3)
    vines(m, .05, 5, ('jungle_wood', 'dripstone_block', 'mossy_cobblestone', 'mossy_stone_bricks', 'andesite', 'jungle_leaves'))
    return m


# ---- Peaks: eight hollow crags with a windswept tree on top, around bare plateaus ----
def peaks():
    G = 78
    CRAG = veins('andesite', 'stone', .3)
    FACE = lambda x, y, z: 'light_gray_terracotta' if noise(x, y * .35, z, 4, 12) > .62 else CRAG(x, y, z)
    MOSS = [(1, 'moss_block'), (2, ['moss_block', 'lime_terracotta', 'lime_terracotta']), (99, FACE)]
    LEAF = ['oak_leaves', 'azalea_leaves', 'oak_leaves', 'azalea_leaves']
    PLANTS = ['short_grass'] * 6 + ['bush'] * 4 + ['fern', 'azure_bluet', 'oxeye_daisy', 'moss_carpet']
    BLOOM = ['oxeye_daisy', 'cornflower', 'fern', 'wildflowers', 'azure_bluet', 'bush']
    m = Map()

    def crags(o, g, seed, share, low=0):
        """Single upright stones along the edges."""
        for (x, z), y in g.items():
            rim = any((x + i, z + j) not in g for i in (-2, 0, 2) for j in (-2, 0, 2))
            v = noise(x, 0, z, 2.0, seed)
            if rim and v > 1 - share * 2 and o.get(x, y, z) == 'moss_block':
                h = 1 + int((v - 1 + share * 2) * 7 + low)
                o.box(x, y, z, x, y + h, z, CRAG)
                if hash01(x, z, seed) < .3: o.set(x, y + h + 1, z, 'stone_slab' if h % 2 else 'andesite_slab', type='bottom')

    def ledge(o, x, z, y, r, seed):
        """A shelf of moss that grows out of the cliff."""
        for i in range(-r, r + 1):
            for k in range(-r, r + 1):
                d = math.hypot(i, k) + .8 * noise(x + i, 0, z + k, 2, seed)
                if d <= r and o.get(x + i, y, z + k) is None:
                    for q in range(0, 1 + round((r - d) * 1.1)): o.set(x + i, y - q, z + k, 'moss_block' if q == 0 else pick(['lime_terracotta', 'stone'], x, q, z) if q < 2 else pick(FACE, x + i, y - q, z + k))

    s = Map()
    cx, cz = 56, 34
    ux, uz = cx / math.hypot(cx, cz), cz / math.hypot(cx, cz)
    U = lambda x, z: (x - cx) * ux + (z - cz) * uz
    V = lambda x, z: -(x - cx) * uz + (z - cz) * ux
    def height(x, z, t):
        u, v = U(x, z), V(x, z)
        k = max(0, min(1, (u + 1.5) / 5.5))
        return k * k * (3 - 2 * k) * (19 - .16 * (v - 2) ** 2) * (1 - .35 * max(0, u - 7) / 5) + 1.8 * noise(x, 0, z, 2.6, 9) * k + (.6 * noise(x, 0, z, 5, 2))
    g = land(s, 17, circle(cx, cz, 12.5, .12, 4), G, MOSS, 32, .42, .1, 0, height, 6, (cx, cz))
    for (x, z), y in g.items():  # steep parts are bare rock
        if max(abs(g.get((x + i, z + j), y) - y) for i, j in DIRS.values()) > 2: s.box(x, y - 3, z, x, y, z, CRAG)
    for (x, z), y in g.items():  # the cave runs in from the ledge and out at one side
        u, v = U(x, z), V(x, z)
        for q in range(1, 8):
            if ((u - 3.5) / 4.6) ** 2 + (v / 4.4) ** 2 + ((q - 1.5) / 5) ** 2 < 1 or ((u - 4) / 2.6) ** 2 + ((q - 1.5) / 3.6) ** 2 < 1 and 0 < v < 16: s.set(x, G + q, z, 'air')
        if u < 7 and abs(v) < 6: s.set(x, G, z, pick(['rooted_dirt', 'packed_mud', 'rooted_dirt', 'coarse_dirt'], x, 0, z) if abs(v + .8 * noise(x, 0, z, 3, 2)) < 2.6 or u > 0 else 'moss_block'); s.get(x, G - 1, z) and s.set(x, G - 1, z, 'packed_mud')
    st = Style('stone', 'spruce_planks', 'oak_log', 'spruce_planks', 'spruce', wood='spruce', light='lantern', colors=('green', 'brown'))
    def spot(u, v): return round(cx + u * ux - v * uz), round(cz + u * uz + v * ux)
    x, z = spot(6.2, -1.5); s.set(x, G, z, 'stone'); s.chest(x, G + 1, z, 'west')
    x, z = spot(5.5, -3.2); s.set(x, G, z, 'stone'); s.set(x, G + 1, z, 'crafting_table'); x, z = spot(6.6, .5); s.set(x, G, z, 'stone'); s.set(x, G + 1, z, 'spruce_slab', type='bottom'); s.set(x, G + 2, z, 'brown_candle', lit='true', candles=3)
    x, z = spot(-7, 5); s.set(x, G, z, 'moss_block'); s.box(x, G + 1, z, x, G + 3, z, 'air'); s.barrel(x, G + 1, z)
    # beams that hold the roof of the cave and a lookout above its mouth
    for v in (-4, 4):
        x, z = spot(-.5, v); y = s.top(x, z, G + 2) or G
        s.box(x, G + 1, z, x, G + 6, z, 'stripped_oak_log')
    a, b = spot(-.5, -5), spot(-.5, 5); s.line((a[0], G + 7, a[1]), (b[0], G + 7, b[1]), 'oak_wood')
    for u in range(-3, 1):
        for v in range(-9, 10):
            x, z = spot(u, v / 2)
            if s.get(x, G + 8, z) is None: s.set(x, G + 8, z, 'spruce_slab', type='bottom')
            if u == -3 and v % 4 == 0 and v: s.set(x, G + 9, z, 'spruce_fence') if s.get(x, G + 9, z) is None else None
    x, z = spot(-1.5, -3); s.set(x, G + 6, z, 'lantern', hanging='true'); s.set(x, G + 7, z, 'oak_wood'); x, z = spot(-1.5, 3); s.set(x, G + 6, z, 'lantern', hanging='true'); s.set(x, G + 7, z, 'oak_wood')
    hx, hz = spot(5, 3.5); hy = s.top(hx, hz)
    for q in range(1, 14):  # steps cut into the front of the crag lead up from the lookout
        x, z = spot(-1 + q * .45, -3.4 + q * .5); y = G + 8 + q
        for i in (0, 1):
            for k in (0, 1): (s.top(x + i, z + k) or 0) >= y - 1 and [s.set(x + i, y + e, z + k, 'air') for e in range(1, 4)]; (s.top(x + i, z + k) or 0) >= y - 1 and s.set(x + i, y, z + k, 'stone' if (i + k) % 2 else 'andesite')
    tx, tz = spot(5.5, 3); ty = s.top(tx, tz)
    bent(s, tx, ty + 1, tz, 9, (ux * 4.5 - uz * 2, uz * 4.5 + ux * 2), 'oak_wood', LEAF, 5.2, .7, 5, 3)
    x, z = spot(5, -2); y = s.top(x, z); s.set(x, y, z, 'stone'); s.barrel(x, y + 1, z)
    crags(s, {k: v for k, v in g.items() if U(*k) < 1}, 5, .22)
    for u, v, y, r in ((8, -10, G - 6, 4), (-6, 9.5, G - 12, 3), (10, 7, G - 14, 4)): ledge(s, *spot(u, v), y, r, 3)
    x, z = spot(-6, 0); s.seats.append((x, G + 9, z))
    for u in range(-9, 1):  # nothing may hang over the start
        for v in range(-3, 4): [s.b.pop((spot(u, v)[0], q, spot(u, v)[1]), None) for q in range(G + 8, G + 40)] if u < -3 else None
    scatter(s, g, [cairn, lamp('spruce'), pebbles('andesite'), stump('spruce', 'brown_mushroom'), railing('spruce'), rock('andesite', 'mossy_cobblestone')], 5, 21, gap=0, within=lambda x, z: U(x, z) < 1)
    fringe(s, g, ['moss_block', 'azalea_leaves', 'moss_block'], 31, .1, 3); patches(s, g, BLOOM, 41)
    s.plants(g, .3, PLANTS, 4, ('moss_block',))
    x, z = spot(-15, -9)
    e = land(s, 3, circle(x, z, 2.6, .2, 2), G - 5, [(1, 'rooted_dirt'), (1, 'packed_mud'), (9, 'stone')], 2, .5, 0, 0, None, 1, (x, z))
    octo(m, s)

    a = Map()
    top = lambda x, z, t: 1.6 * noise(x, 0, z, 6, 3) * (abs(z) > 5) + (2 if abs(z) > 9 and x > 36 else 0)
    shape = lambda x, z: min(circle(39, 0, 12, .14, 5, 1.1, 1.15)(x, z), circle(29, 0, 7, .1, 6)(x, z))
    g = land(a, 17, shape, G - 5, MOSS, 27, .4, .12, 0, top, 4, (38, 0))
    paint(a, g, ['rooted_dirt', 'packed_mud', 'rooted_dirt', 'coarse_dirt'], lambda x, z: way((20, 0), (40, 0), 2.6)(x, z) or way((39, -16), (39, 16), 2.4, 1)(x, z))
    crags(a, g, 7, .3, 1)
    ledge(a, 33, 13, G - 11, 4, 2); ledge(a, 47, -9, G - 12, 5, 3); ledge(a, 28, -7, G - 9, 3, 6)
    # a mountain hut: stone below, timber above, open towards the middle
    y = G - 5
    for x in range(43, 49):
        for z in range(-4, 5): a.box(x, y + 1, z, x, y + 9, z, 'air'); a.set(x, y, z, 'spruce_planks' if 43 < x < 48 and abs(z) < 4 else 'cobblestone'); a.box(x, y - 3, z, x, y - 1, z, CRAG)
    for x in range(43, 49):
        for z in range(-4, 5):
            if x in (43, 48) or abs(z) == 4:
                corner = x in (43, 48) and abs(z) == 4
                if x == 43 and abs(z) < 3: continue
                for q in range(1, 5): a.set(x, y + q, z, 'oak_log' if corner else pick(['cobblestone', 'mossy_cobblestone', 'andesite'], x, q, z) if q < 2 else 'glass_pane' if q in (2, 3) and (x - z) % 3 == 0 else 'spruce_planks')
    o = Map(); gable(o, 6, 9, 0, 'spruce', 'mangrove', 'oak_planks'); a.put(o, 43, y + 5, -4)
    fit(a, [(x, z) for x in range(44, 48) for z in range(-3, 4)], y + 1, 4, 'living', st, 2, ('chest',), {(44, 0), (45, 0), (47, 0), (44, -1), (44, 1)}); a.set(47, y + 1, 0, 'smithing_table'); a.set(47, y + 2, 0, 'air'); a.set(45, y + 5, 0, 'spruce_planks'); a.set(45, y + 4, 0, 'lantern', hanging='true')
    logs_ = Map(); logs(logs_); a.put(logs_, 41, a.top(41, 7), 7); a.set(42, a.top(42, -6) + 1, -6, 'spruce_fence'); a.barrel(39, a.top(39, -12) + 1, -12); a.barrel(39, a.top(39, 12) + 1, 12); a.barrel(33, a.top(33, 0) + 1, 4) if a.top(33, 4) == y else a.barrel(33, a.top(33, 4) + 1, 4)
    bent(a, 34, a.top(34, -7) + 1, -7, 6, (-2, -3), 'oak_wood', LEAF, 3.4, 0, 2, 2)
    a.box(49, y - 2, 2, 49, y + 10, 2, ['cobblestone', 'mossy_cobblestone', 'cobblestone']); a.box(49, y - 2, 3, 49, y + 3, 3, 'cobblestone'); a.set(49, y + 4, 3, 'cobblestone_slab', type='bottom'); a.set(49, y + 11, 2, 'campfire', lit='true')  # chimney
    for z in range(-3, 4):  # flower boxes at the back, a porch at the front
        if a.get(48, y + 2, z) == 'glass_pane' and a.get(49, y + 1, z) is None: a.set(49, y + 1, z, 'spruce_trapdoor', facing='east', open='false', half='top'); a.set(49, y + 2, z, 'potted_oxeye_daisy')
    for z in (-3, 3): a.box(41, y + 1, z, 41, y + 3, z, 'spruce_fence') if a.get(41, y, z) and a.get(41, y + 1, z) is None else None
    scatter(a, g, [rack, cairn, crates('spruce'), trunk('oak'), lamp('spruce'), cart('spruce', 'hay_block', 'hay_block', 'moss_block'), rock('andesite', 'mossy_cobblestone'), hive, railing('spruce')], 10, 22, gap=0)
    fringe(a, g, ['moss_block', 'azalea_leaves', 'moss_block'], 32, .1, 3); patches(a, g, BLOOM, 42); a.plants(g, .3, PLANTS, 2, ('moss_block',))
    e = land(a, 5, circle(33, 33, 4, .2, 3), G - 8, MOSS, 14, .45, .1, 0, None, 2, (33, 33)); crags(a, e, 3, .25); a.barrel(33, G - 7, 33); a.plants(e, .4, PLANTS, 9, ('moss_block',))
    quad(m, a)

    # the middle: a cross of paths, four shoulders of rock and an open belfry
    B = G - 6
    shape = lambda x, z: circle(0, 0, 19, .1, 8)(x, z) * (1 + .06 * math.cos(4 * math.atan2(z, x)))
    top = lambda x, z, t: 0 if min(abs(x), abs(z)) < 4 or math.hypot(x, z) < 9 else (min(abs(x), abs(z)) - 3) * .55 + 1.3 * noise(x, 0, z, 4, 6)
    g = land(m, 24, shape, B, MOSS, 27, .4, .12, 0, top, 9)
    paint(m, g, ['rooted_dirt', 'packed_mud', 'rooted_dirt', 'coarse_dirt'], lambda x, z: g[x, z] <= B + 1 and (min(abs(x), abs(z)) < 3 + .8 * noise(x, 0, z, 2, 3) or math.hypot(x, z) < 8.5 + noise(x, 0, z, 3, 3)))
    crags(m, g, 11, .3, 1)
    for x, z, y, r in ((17, 12, B - 8, 5), (-16, 13, B - 6, 5), (-14, -15, B - 9, 5), (13, -16, B - 7, 5)): ledge(m, x, z, y, r, x)
    m.disc(0, B, 0, 4.4, ['stone_bricks', 'andesite', 'cobblestone']); m.disc(0, B + 1, 0, 3.3, 'stone_brick_slab')
    m.set(0, B + 1, 0, 'polished_andesite'); m.set(0, B + 2, 0, 'enchanting_table')
    for x in (-3, 3):
        for z in (-3, 3): m.set(x, B + 1, z, 'cobblestone'); m.box(x, B + 2, z, x, B + 6, z, 'stripped_oak_log'); m.set(x - (x > 0) + (x < 0), B + 6, z, 'spruce_stairs', facing='east' if x > 0 else 'west', half='top'); m.set(x, B + 6, z - (z > 0) + (z < 0), 'spruce_stairs', facing='south' if z > 0 else 'north', half='top')
    hip(m, -4, -4, 4, 4, B + 7, 'spruce', 'lightning_rod'); steps(m, -5, -5, 5, 5, B + 6, 'mangrove'); m.set(0, B + 9, 0, 'spruce_planks'); m.set(0, B + 8, 0, 'iron_chain', axis='y'); m.set(0, B + 7, 0, 'bell', attachment='ceiling', facing='north')
    for i, (x, z) in enumerate(((11, 10), (-11, 11), (-10, -11))): bent(m, x, m.top(x, z) + 1, z, 8 + i, (x * .35, z * .35), 'oak_wood', LEAF, 4.4, .6, i, 3)
    x, z = 11, -11  # the fourth shoulder has a cairn with a mast
    y = m.top(x, z); m.ball(x, y + 1, z, 2.6, 2.6, 2.6, ['cobblestone', 'andesite', 'mossy_cobblestone']); m.box(x, y + 3, z, x, y + 9, z, 'spruce_fence'); m.set(x, y + 10, z, 'lantern', hanging='false')
    for i in range(1, 6): m.set(x + i if i < 4 else x + 3, y + 9 - (i > 3) * (i - 3), z, ('orange', 'yellow', 'white', 'orange', 'yellow')[i - 1] + '_wool')
    for i, (x, z, f) in enumerate(((13, 0, 'west'), (0, 13, 'north'), (-13, 0, 'east'), (0, -13, 'south'))): m.chest(x, m.top(x, z) + 1, z, f)
    for x, z in ((7, 5), (-5, 7), (-7, -5), (5, -7)): m.barrel(x, m.top(x, z) + 1, z)
    for x, z in ((11, 10), (-11, 11), (-10, -11), (11, -11)): flags(m, (3 if x > 0 else -3, B + 6, 3 if z > 0 else -3), (x, m.top(x, z, B + 9) + 5 if x * z > 0 or x < 0 else y + 8, z), ('red', 'yellow', 'white', 'green', 'light_blue'), .4)
    scatter(m, g, [cairn, bench('spruce'), lamp('spruce'), pebbles('andesite'), rock('andesite', 'mossy_cobblestone'), stump('oak', 'brown_mushroom')], 10, 23, ('moss_block', 'rooted_dirt', 'packed_mud', 'coarse_dirt'), 0, lambda x, z: min(abs(x), abs(z)) > 2 and math.hypot(x, z) > 6)
    fringe(m, g, ['moss_block', 'azalea_leaves', 'moss_block'], 33, .1, 3); patches(m, g, BLOOM, 43)
    m.plants(g, .3, PLANTS, 8, ('moss_block',))
    relief(m, ('andesite', 'stone', 'light_gray_terracotta'), ['andesite', 'stone', 'mossy_cobblestone', 'stone'], G - 9, 51, .26)
    under(m, .04, 61, ('lantern',), ('hanging_roots', 'cave_vines', 'hanging_roots'), G - 16)
    ease(m, {'andesite': 'andesite', 'stone': 'stone', 'cobblestone': 'cobblestone'}, .7, .3)
    vines(m, .012, 5, ('andesite', 'stone'))
    return m


# ---- Fox: a wood of tall firs where a giant fox sleeps on its den ----
def fox():
    G = 76
    EARTH = [(1, 'grass_block'), (2, ['dirt', 'rooted_dirt', 'dirt', 'coarse_dirt']), (99, veins('stone', 'andesite', .3))]
    TRAIL = ['coarse_dirt', 'rooted_dirt', 'coarse_dirt', 'podzol']
    LEAF = ['spruce_leaves', 'oak_leaves', 'spruce_leaves', 'spruce_leaves']
    ROCK = mix('andesite', 5, 'stone', 4, 'mossy_cobblestone', 2)
    PLANTS = ['short_grass'] * 9 + ['fern'] * 6 + ['large_fern', 'bush', 'leaf_litter', 'leaf_litter', 'orange_tulip', 'oxeye_daisy', 'brown_mushroom', 'spruce_sapling', 'firefly_bush', 'sweet_berry_bush']
    BLOOM = ['fern', 'orange_tulip', 'wildflowers', 'oxeye_daisy', 'large_fern', 'poppy']
    m = Map()

    def wood(o, g, spots, seed):
        for i, (x, z, h) in enumerate(spots):
            y = o.top(x, z)
            if y is not None: fir(o, x, y + 1, z, h, ('spruce_log', 'oak_log', 'spruce_log')[i % 3], LEAF, seed + i)

    a = Map()
    top = lambda x, z, t: 1.5 * noise(x, 0, z, 8, 3) + (3 * max(0, 1 - math.hypot(x - 60, z) / 9))
    g = land(a, 68, arc(53, 21, .47, .09, 5, .25), G + 1, EARTH, 12, .55, .18, 0, top, 5)
    paint(a, g, TRAIL, lambda x, z: way((52, -24), (52, 24), 1.7, 2)(x, z) or way((43, 0), (55, 0), 1.5)(x, z))
    # the forester's hut between the two starts
    st = Style('cobblestone', 'spruce_planks', 'stripped_spruce_log', 'spruce_planks', 'dark_oak', wood='spruce', colors=('orange', 'brown'))
    y = max(a.top(x, z) for x in range(56, 62) for z in range(-3, 4))
    for x in range(56, 63):
        for z in range(-3, 4):
            a.box(x, y + 1, z, x, y + 9, z, 'air'); a.box(x, y - 4, z, x, y, z, 'stone'); a.set(x, y, z, 'cobblestone' if x in (56, 62) or abs(z) == 3 else 'spruce_planks')
            if x in (56, 62) or abs(z) == 3:
                for q in range(1, 5):
                    if x == 56 and abs(z) < 2 and q < 4: continue
                    a.set(x, y + q, z, 'spruce_log' if x in (56, 62) and abs(z) == 3 else 'glass_pane' if q in (2, 3) and (abs(z) == 3 and x == 59 or x == 62 and z == 0) else 'stripped_spruce_wood' if q % 2 else 'spruce_planks')
    o = Map(); gable(o, 7, 7, 0, 'dark_oak', 'spruce', 'stripped_spruce_wood'); a.put(o, 56, y + 5, -3)
    a.box(62, y + 1, 2, 63, y + 11, 2, ['cobblestone', 'mossy_cobblestone', 'cobblestone']); a.set(62, y + 12, 2, 'campfire', lit='true')
    fit(a, [(x, z) for x in range(57, 62) for z in range(-2, 3)], y + 1, 4, 'living', st, 3, (), {(57, 0), (57, 1), (57, -1), (61, 0), (61, -1), (61, 1), (58, 0), (60, 2)}); a.set(61, y + 1, 0, 'smithing_table'); a.set(61, y + 1, -1, 'anvil', facing='north'); a.set(61, y + 1, 1, 'crafting_table'); a.set(60, y + 1, 2, 'furnace', facing='north', lit='true')
    a.set(59, y + 5, 0, 'spruce_planks'); a.set(59, y + 4, 0, 'lantern', hanging='true')
    for z in (-1, 0, 1): a.set(55, y, z, 'cobblestone_stairs', facing='east'); [a.set(55, y + q, z, 'air') for q in (1, 2, 3)]; a.set(54, y - 1, z, pick(TRAIL, 54, 0, z)); a.box(54, y, z, 54, y + 3, z, 'air')
    o = Map(); logs(o); a.put(o, 58, a.top(58, 6), 6, 1); o = Map(); camp(o); a.put(o, 47, a.top(47, 0), 0)
    for s in (1, -1):
        wood(a, g, [(x, s * z, h) for x, z, h in ((61, 8, 21), (57, 20, 19), (44, 9, 15), (63, 13, 14), (52, 26, 15), (42, 17, 18), (59, 25, 12))], 5 if s > 0 else 25)
        boulder(a, g, 46, s * 21, 1.8, ROCK, 3, .8); boulder(a, g, 58, s * 15, 1.6, ROCK, 5); boulder(a, g, 45, s * 5, 1.3, ROCK, 5)
        a.chest(49, a.top(49, s * 20) + 1, s * 20, 'west'); a.barrel(56, a.top(56, s * 10) + 1, s * 10)
        a.line((50, a.top(50, s * 9) + 1, s * 9), (53, a.top(50, s * 9) + 1, s * 8), 'stripped_oak_log', axis='x'); a.barrel(47, a.top(47, s * 13) + 1, s * 13)
        a.seats.append((51, G + 11, s * 15))
        for x in range(49, 54):
            for z in range(13, 18): [a.b.pop((x, q, s * z), None) for q in range(G + 6, G + 40)]
    for z in (-3, 3): a.box(54, a.top(54, z) + 1, z, 54, y + 3, z, 'spruce_fence')  # the porch
    a.box(54, y + 4, -3, 55, y + 4, 3, 'dark_oak_slab', type='bottom'); a.set(54, y + 3, -2, 'lantern', hanging='true')
    for x in (58, 60):
        for z, f in ((-4, 'north'), (4, 'south')): a.free(x, y + 1, z, 'spruce_trapdoor', facing=f, open='false', half='top'); a.free(x, y + 2, z, 'potted_fern')
    scatter(a, g, [burrow, trunk('spruce'), toadstools, cub, lamp('spruce'), stump('oak'), tent('green'), crates('spruce'), hive, railing('spruce'), pebbles('mossy_cobblestone'), signpost('spruce')], 16, 21)
    fringe(a, g, ['oak_leaves', 'moss_block', 'spruce_leaves'], 31); patches(a, g, BLOOM, 41)
    a.plants(g, .5, PLANTS, 5)
    quad(m, a)

    d = Map()  # wooded crescents on the diagonals, drawn on the axis and turned by 45 degrees by hand
    shape = lambda x, z: arc(39.5, 13, .3, .14, 9, .3)((x + z) / math.sqrt(2), (z - x) / math.sqrt(2))
    g = land(d, 50, shape, G - 1, EARTH, 10, .55, .2, 0, lambda x, z, t: 1.4 * noise(x, 0, z, 6, 6), 8)
    paint(d, g, TRAIL, way((36, 20), (20, 36), 1.4, 1))
    wood(d, g, ((33, 26, 17), (25, 34, 20), (31, 31, 13), (22, 31, 12)), 40)
    boulder(d, g, 27, 27, 1.7, ROCK, 3, .8); boulder(d, g, 36, 20, 1.5, ROCK, 6)
    d.chest(29, d.top(29, 25) + 1, 25, 'west'); d.barrel(21, d.top(21, 35) + 1, 35) if d.top(21, 35) else None
    scatter(d, g, [toadstools, trunk('spruce'), burrow, cub, stump('spruce', 'brown_mushroom'), lamp('spruce'), pebbles('mossy_cobblestone')], 7, 22)
    fringe(d, g, ['oak_leaves', 'moss_block', 'spruce_leaves'], 32); patches(d, g, BLOOM, 42)
    d.plants(g, .5, PLANTS, 6)
    e = land(d, 3, circle(43, 34, 3.2, .2, 4), G, EARTH, 4, .5, .2, 0, None, 3, (43, 34)); d.barrel(43, G + 1, 34); d.plants(e, .5, PLANTS, 3)
    e = land(d, 3, circle(34, 0, 3.0, .2, 4), G - 1, EARTH, 4, .5, .2, 0, None, 3, (34, 0)); d.plants(e, .5, PLANTS, 3)
    d.box(36, G, 0, 41, G, 0, 'spruce_log', axis='x'); d.box(27, G - 1, 1, 32, G - 1, 1, 'stripped_oak_log', axis='x')  # fallen trunks as bridges
    quad(m, d)

    B = G - 2
    top = lambda x, z, t: round(2.2 * max(0, 1 - math.hypot(x + 5, z + 5) / 11.5) ** .6) - (t > .8) * 1 + .5 * noise(x, 0, z, 7, 4)
    g = land(m, 32, circle(0, 0, 27.5, .06, 8), B, EARTH, 24, .5, .12, 0, top, 6)
    paint(m, g, TRAIL, lambda x, z: abs(math.hypot(x, z) - 17.5 - 1.5 * noise(x, 0, z, 6, 4)) < 1.3 or any(way(p, q, 1.3, 1)(x, z) for p, q in (((17, 0), (28, 0)), ((0, 17), (0, 28)), ((-17, 0), (-28, 0)), ((0, -17), (0, -28)))))
    # ---- the fox: a ring of a body, the tail closes it and lies over the nose ----
    f, H = Map(), B + 3
    FUR = ['orange_terracotta', 'stripped_acacia_wood', 'orange_terracotta', 'acacia_planks', 'stripped_acacia_wood']
    BACK_ = ['stripped_acacia_wood', 'smooth_red_sandstone', 'stripped_acacia_wood', 'orange_terracotta']
    belly = lambda x, y, z: 'smooth_quartz' if y <= H - 1 and hash01(x, y, z) < .8 else 'white_terracotta'
    fur = lambda x, y, z: pick(BACK_ if y > H + 4 else FUR, x, y, z)
    P = lambda deg, r=7.2: (-4.5 + r * math.cos(math.radians(deg)), -4.5 + r * math.sin(math.radians(deg)))
    for i in range(0, 71):  # rump to shoulders
        t = i / 70; x, z = P(20 - 215 * t); r = 4.6 + 1.1 * math.sin(math.pi * min(1, t * 1.5)) - .9 * t * (t > .6)
        f.ball(x, H + 1.2, z, r * .93, r * 1.02, r * .93, fur, lambda i, j, k: j >= B)
    for i in range(0, 46):  # the tail
        t = i / 45; x, z = P(30 + 108 * t, 9.4 + 1.2 * math.sin(math.pi * t)); r = 1.8 + 2.3 * math.sin(math.pi * min(1, t * .62 + .16)) - 1.4 * max(0, t - .8) / .2
        f.ball(x, H - .2, z, r, r * .95, r, 'smooth_quartz' if t > .74 else 'white_terracotta' if t > .68 else ['orange_concrete', 'orange_terracotta', 'orange_terracotta', 'stripped_acacia_wood'], lambda i, j, k: j >= B)
    hx, hz = P(176, 8.6)  # the head rests beside the tail tip and looks along +z
    f.ball(hx, H + 1.6, hz, 4.1, 3.4, 4.0, lambda x, y, z: 'smooth_quartz' if y <= H else pick(['orange_concrete', 'orange_terracotta', 'orange_terracotta'], x, y, z), lambda i, j, k: j >= B)
    for q in range(1, 7): f.ball(hx + .2, H + .6 - q * .12, hz + 3 + q * .8, max(.9, 2.6 - q * .3), max(.8, 2.0 - q * .2), 1, lambda x, y, z: 'smooth_quartz' if y <= H else 'orange_concrete', lambda i, j, k: j >= B)
    nx, nz = round(hx), round(hz)
    f.set(nx, H + 1, nz + 9, 'black_concrete'); f.set(nx, H, nz + 9, 'smooth_quartz')
    for s in (-1, 1):
        for q, w in enumerate((1.7, 1.5, 1.1, .7, .1)):  # ears
            f.ball(hx + s * 2.7, H + 5 + q, hz - .6, w, .5, .8, 'orange_concrete' if q < 3 else 'black_terracotta')
        f.set(hx + s * 2.7, H + 5, hz + .4, 'pink_terracotta'); f.set(hx + s * 2.7, H + 6, hz + .4, 'pink_terracotta')
        for q in (-1, 0, 1): f.set(nx + s * (2 + (q > 0)), H + 2 - (q == 0), nz + 3 + (q < 1), 'black_terracotta')  # closed eyes
    x, z = P(-150, 10.6)
    for i in range(8): f.ball(x - 1 + i * .15, H - 1.4, z + 2 + i * .8, 1.3, 1.2, 1.1, 'black_terracotta' if i > 4 else 'brown_terracotta' if i > 3 else 'orange_terracotta', lambda i, j, k: j >= B)  # a paw
    for p, v in f.b.items(): m.b[p] = v
    for s in (-1, 1):  # whiskers
        for q in (0, 1): m.line((nx + s * 3, H + q, nz + 6), (nx + s * 5, H + q * 2 - (1 - q), nz + 6), 'iron_chain', axis='x')
    # the den below: a hollow under the fox with two ways in
    D = B - 5
    cells = set()
    for x in range(-11, 3):
        for z in range(-11, 3):
            r = math.hypot(x + 4.5, z + 4.5)
            if r < 5.6: cells.add((x, z)); m.box(x, D + 1, z, x, D + 3 + (r < 4), z, 'air'); m.set(x, D, z, pick(['coarse_dirt', 'rooted_dirt', 'packed_mud'], x, 0, z))
    for i in range(0, 15):  # the ramp out to the open side
        x, z = -1 + i * .8, -1 + i * .8; y = D + min(5, max(0, (i - 3) * .55))
        for p in (-1, 0, 1):
            for q in (-1, 0, 1):
                a_, b_ = round(x) + p, round(z) + q
                if y < B: m.box(a_, round(y) + 1, b_, a_, round(y) + 4, b_, 'air'); m.set(a_, round(y), b_, pick(TRAIL, a_, 0, b_))
    for i in range(5): w = i * 1.25 + .4; x, z = round(-4.5 + 4 * math.cos(w)), round(-4.5 + 4 * math.sin(w)); m.box(x, D + 1, z, x, D + 4, z, 'oak_wood')
    m.set(-5, D + 5, -5, 'dirt'); m.set(-5, D + 4, -5, 'lantern', hanging='true'); m.set(-4, D + 1, -5, 'enchanting_table'); m.set(-9, D + 1, -3, 'decorated_pot'); m.set(-3, D + 1, -9, 'bookshelf'); m.barrel(8, m.top(8, -9) + 1, -9); m.barrel(-9, m.top(-9, 9) + 1, 9); m.set(-7, D + 1, -7, 'hay_block', axis='y'); m.set(-6, D + 1, -7, 'orange_carpet'); m.set(-7, D + 1, -6, 'white_carpet')
    wood(m, g, ((20, 9, 15), (9, 21, 18), (-20, 13, 17), (-11, 22, 13), (22, -7, 18), (13, -20, 16), (5, -23, 13), (-22, 3, 13), (17, 17, 12), (20, -16, 13), (-20, -16, 14)), 60)
    for x, z, r in ((14, 5, 1.6), (4, 14, 1.4), (22, 2, 1.8), (-15, 17, 1.9), (9, -14, 1.5), (-23, -7, 1.7)): boulder(m, g, x, z, r, ROCK, x, .8)
    for x, z, h in ((8, 1, 2), (2, 9, 2), (10, 6, 1)):  # big toadstools
        y = m.top(x, z); m.box(x, y + 1, z, x, y + h, z, 'mushroom_stem'); m.ball(x, y + h + 1, z, 1.4, .9, 1.4, 'red_mushroom_block' if h > 1 else 'brown_mushroom_block', lambda i, j, k: j > y + h)
    for x, z, k in ((13, -3, 'west'), (-3, 13, 'north'), (13, 13, 'west'), (13, -12, 'south')): m.box(x, m.top(x, z) + 1, z, x, m.top(x, z) + 4, z, 'air'); m.chest(x, m.top(x, z) + 1, z, k)
    scatter(m, g, [cub, trunk('spruce'), burrow, toadstools, lamp('spruce'), stump('oak'), bench('spruce'), cub, pebbles('mossy_cobblestone'), signpost('spruce'), hive], 18, 23)
    fringe(m, g, ['oak_leaves', 'moss_block', 'spruce_leaves'], 33); patches(m, g, BLOOM, 43)
    m.plants(g, .45, PLANTS, 8)
    relief(m, ('andesite', 'stone'), ['andesite', 'mossy_cobblestone', 'stone'], G - 5, 51, .26)
    under(m, .04, 61, ('lantern',), ('hanging_roots', 'cave_vines', 'hanging_roots'), G - 6)
    ease(m, {'andesite': 'andesite', 'stone': 'stone', 'mossy_cobblestone': 'mossy_cobblestone', 'smooth_quartz': 'smooth_quartz', 'smooth_red_sandstone': 'smooth_red_sandstone', 'stripped_acacia_wood': 'acacia', 'acacia_planks': 'acacia'}, .5, .2)
    return m


# ---- Dubai: three plazas in a row, a stepped tower that ends far above everything and two sail hotels ----
def dubai():
    G = 58
    PAVE = lambda x, y, z: 'polished_andesite' if hash01(x, z, 2) < .06 else veins('andesite', 'stone', .4, 2.2)(x, y, z)
    BASE = [(1, PAVE), (99, veins('stone', 'andesite', .25))]
    HEDGE, BED = ['moss_block', 'azalea_leaves', 'moss_block'], ['short_grass', 'azure_bluet', 'allium', 'short_grass', 'pink_tulip', 'white_tulip', 'azalea', 'oxeye_daisy', 'flowering_azalea']
    glass = Style('polished_deepslate', 'light_gray_concrete', 'gray_concrete', 'polished_andesite', 'smooth_stone', wood='dark_oak', light='sea_lantern', colors=('cyan', 'light_gray'))
    hotel = Style('smooth_quartz', 'white_concrete', 'quartz_pillar', 'birch_planks', 'smooth_quartz', wood='birch', light='sea_lantern', colors=('light_blue', 'yellow'))
    m = Map()

    def bed_(o, x1, z1, x2, z2, y, palms=(), h=7):
        """A raised flower bed with a hedge around it and benches along its long side."""
        for x in range(x1, x2 + 1):
            for z in range(z1, z2 + 1):
                if o.get(x, y, z) is None: continue
                if x in (x1, x2) or z in (z1, z2): o.set(x, y + 1, z, pick(HEDGE, x, y, z))
                else: o.set(x, y, z, 'grass_block'); o.set(x, y + 1, z, BED[int(hash01(x, z, 7) * len(BED))])
        for i, (x, z) in enumerate(palms): palm(o, x, y + 1, z, h + i % 3 * 2 - 1, (1.2 * (-1) ** i, .8), 'jungle_log', 'jungle_leaves', 3)

    def benches(o, y, *spots):
        for x, z, f in spots:
            for q in range(3): o.set(x + (q if f in ('north', 'south') else 0), y + 1, z + (q if f in ('east', 'west') else 0), 'jungle_stairs', facing=BACK[f])

    def lamps(o, y, *spots):
        for x, z in spots:
            if o.get(x, y, z): o.set(x, y + 1, z, 'polished_deepslate_wall'); o.box(x, y + 2, z, x, y + 4, z, 'iron_bars'); o.set(x, y + 5, z, 'sea_lantern'); o.set(x, y + 6, z, 'smooth_stone_slab', type='bottom')

    def pool(o, inside, reach, y, jets=(), at=(0, 0)):
        for x in range(at[0] - reach, at[0] + reach + 1):
            for z in range(at[1] - reach, at[1] + reach + 1):
                v = inside(x, z)
                if v <= 1: o.set(x, y, z, 'water'); o.set(x, y - 1, z, 'cyan_concrete' if (x + z) % 5 else 'sea_lantern'); o.set(x, y - 2, z, 'stone')
                elif v <= 2: o.set(x, y, z, 'smooth_stone'); o.set(x, y + 1, z, 'smooth_stone_slab', type='bottom')
        for x, z in jets:
            for d in DIRS.values(): o.set(x + d[0], y, z + d[1], 'chiseled_stone_bricks')
            o.set(x, y, z, 'chiseled_stone_bricks'); o.set(x, y + 1, z, 'diorite_wall'); o.set(x, y + 2, z, 'light_blue_stained_glass'); o.set(x, y + 3, z, 'light_blue_stained_glass_pane')

    STONE = ('andesite', 'stone', 'polished_andesite')
    def edge(o, g, seed, keep=lambda x, z: False):
        """A glass balustrade with lights along parts of the rim, a trim of light stone below it."""
        for (x, z), y in sorted(g.items()):
            if all((x + i, z + j) in g for i, j in DIRS.values()) or o.get(x, y, z) is None: continue
            o.set(x, y - 1, z, 'smooth_stone'); o.set(x, y - 4, z, 'polished_andesite') if o.get(x, y - 4, z) else None
            if o.get(x, y + 1, z) or keep(x, z) or noise(x, 0, z, 7, seed) < -.1: continue
            if (x + z) % 6 == 0: o.set(x, y + 1, z, 'smooth_quartz'); o.set(x, y + 2, z, 'sea_lantern' if (x - z) % 4 == 0 else 'smooth_quartz_slab', **({} if (x - z) % 4 == 0 else {'type': 'bottom'}))
            else: o.set(x, y + 1, z, 'light_blue_stained_glass_pane')
    s = Map()  # two different places for the starts, both small round gardens
    for (cx, cz) in ((114, 16), (79, 37)):
        g = land(s, 11, circle(cx, cz, 9, .05, 3), G, BASE, 6, .5, .1, 0, None, 3, (cx, cz))
        for (x, z) in g:
            d, side = math.hypot(x - cx, z - cz), (x - cx) * (cx - 80) * .02 + (z - cz)
            if d > 5.6 and side > 1.5: s.set(x, G, z, 'grass_block'); s.set(x, G + 1, z, pick(HEDGE, x, 0, z) if d > 7.3 or d < 6.4 else BED[int(hash01(x, z, 7) * len(BED))])
            elif d < 3.4: s.set(x, G, z, 'polished_andesite' if d > 2.4 else 'smooth_stone' if (x + z) % 2 else 'light_gray_concrete')
        palm(s, cx + 2, G + 1, cz + 6, 9, (.8, 1)); palm(s, cx - 5, G + 1, cz + 4, 6, (-1, .6), size=3)
        benches(s, G, (cx - 1, cz + 5, 'north')); s.set(cx - 1, G + 1, cz + 6, 'azalea_leaves')
        lamps(s, G, (cx + 6, cz - 3), (cx - 6, cz - 2))
        s.chest(cx + 5, G + 1, cz + 1, 'west'); s.barrel(cx - 3, G + 1, cz + 2); s.barrel(cx + 3, G + 1, cz - 5)
        s.box(cx - 1, G - 1, cz - 9, cx + 1, G - 1, cz - 8, 'smooth_stone'); s.box(cx - 1, G, cz - 10, cx + 1, G, cz - 8, 'smooth_stone_slab', type='top')
        s.seats.append((cx, G + 9, cz - 1))
        scatter(s, g, [lounger, planter('azalea', 'flowering_azalea')], 2, 21, STONE + ('smooth_stone',), 0, lambda x, z: z < cz + 4)
        edge(s, g, 31, lambda x, z: z < cz - 6); fringe(s, g, ['azalea_leaves', 'flowering_azalea_leaves', 'moss_block'], 32, .15)
    for i in (0, 2):
        for f in (False, True): m.stamp(s, 0, 0, i, f)

    # ---- the plaza with the two hotels, in two levels ----
    a, L = Map(), G + 2
    shape = lambda x, z: max((abs(x - 73) / 30) ** 4 + (abs(z) / 23) ** 4, 0) * (1 + .1 * noise(x, 0, z, 5, 3))
    g = land(a, 105, shape, G, BASE, 8, .5, .1, 0, lambda x, z, t: 2 if x < 76 else 0, 3)
    for z in range(-6, 7): a.set(76, G + 1, z, 'stone_stairs', facing='west'); a.set(75, G + 2, z, 'smooth_stone_slab', type='top'); a.set(75, G + 1, z, 'stone'); a.set(77, G, z, 'stone'); a.set(76, G, z, 'stone')
    for z in [q for q in range(-23, 24) if abs(q) > 6]:
        if a.get(75, L, z): a.set(75, L + 1, z, pick(HEDGE, 0, 0, z)); a.set(76, G + 1, z, 'smooth_stone') if a.get(76, G, z) else None
    for s_ in (1, -1):
        bed_(a, 56, min(s_ * 17, s_ * 20), 72, max(s_ * 17, s_ * 20), L, ((60, s_ * 18), (68, s_ * 19)))
        bed_(a, 82, min(s_ * 16, s_ * 19), 93, max(s_ * 16, s_ * 19), G, ((85, s_ * 17), (91, s_ * 18)))
        benches(a, G, (84, s_ * 15, 'north' if s_ > 0 else 'south'), (89, s_ * 15, 'north' if s_ > 0 else 'south'))
        lamps(a, L, (73, s_ * 8), (49, s_ * 8)); lamps(a, G, (79, s_ * 8), (97, s_ * 8))
        o = Map()  # a hotel shaped like a sail: a curved white back, a glass front and a mast
        H = 46
        for y in range(0, H + 1):
            t = y / H
            front = 9.5 * math.cos(t * math.pi / 2) ** .62 + 1.2
            half = 5.6 * (1 - t ** 2.4) ** .7 + .6
            for x in range(0, 13):
                for z in range(-7, 8):
                    if x > front or abs(z) > half * (1 - .45 * (x / (front + .01)) ** 3) + .3: continue
                    inner = 0 < x < front - 1 and abs(z) + 1 <= half * (1 - .45 * ((x + 1) / (front + .01)) ** 3) + .3
                    if y % 6 == 0 and y: v = 'birch_planks' if inner else 'white_concrete'
                    elif y == 0: v = 'polished_diorite'
                    elif inner: v = 'air'
                    elif x == 0: v = 'white_concrete' if abs(z) > 1 or y % 3 == 0 else 'light_blue_stained_glass'
                    elif abs(z) > half - 1.2 and x < front - 2: v = 'smooth_quartz' if x % 3 == 0 else 'light_blue_stained_glass' if y % 6 not in (5,) else 'white_concrete'
                    else: v = 'light_blue_stained_glass' if y % 6 != 3 else 'cyan_stained_glass'
                    o.set(x, y, z, v)
        for (x, y, z), v in list(o.b.items()):  # a balcony line on every floor
            if y % 6 == 0 and y and x > 0 and v[0] != 'smooth_quartz_slab':
                for i, j in DIRS.values():
                    if (x + i, y, z + j) not in o.b: o.set(x + i, y, z + j, 'smooth_quartz_slab', type='top'); o.get(x + i, y + 1, z + j) is None and (x + i, y + 1, z + j) not in o.cuts and o.set(x + i, y + 1, z + j, 'light_gray_stained_glass_pane')
        for y in range(0, H + 1):  # ribs that follow the curve
            t = y / H; f = 9.5 * math.cos(t * math.pi / 2) ** .62 + 2.0
            for z in (-3, 3): o.set(round(f), y, z * (1 - t * .8), 'white_concrete')
            o.set(-1, y, 0, 'quartz_pillar', axis='y')
        o.box(-1, H, 0, -1, H + 9, 0, 'smooth_quartz'); o.box(-1, H + 10, 0, -1, H + 13, 0, 'iron_bars'); o.set(-1, H + 14, 0, 'lightning_rod')
        o.disc(-4, 36, 0, 4.2, 'green_concrete'); o.disc(-4, 36, 0, 4.9, 'smooth_quartz', 4.2); o.box(-5, 36, -1, -5, 36, 1, 'white_concrete'); o.box(-3, 36, -1, -3, 36, 1, 'white_concrete'); o.set(-4, 36, 0, 'white_concrete')
        for q in range(4): o.box(-1 - q, 32 + q, -1, -1, 32 + q, 1, 'white_concrete')  # the arm that carries the helipad
        for f in range(7):
            y = f * 6 + 1
            cells = {(x, z) for x in range(0, 12) for z in range(-7, 8) if (x, y, z) in o.cuts and (x, y, z) not in o.b}
            if len(cells) < 6: continue
            lx = max((x for x, z in cells if z == -2), default=1); lad = (1, -3) if (1, -3) in cells else (1, -2) if (1, -2) in cells else (1, 0)
            fit(o, cells, y, 5, ('lounge', 'bed', 'kitchen', 'bath', 'office', 'bed', 'lounge')[f], hotel, f, ('barrel',) if f in (3,) else ('chest',) if f == 6 else (), {lad, (lad[0] + 1, lad[1]), (lad[0], lad[1] + 1), *(((x, z) for x in range(5, 12) for z in (-1, 0, 1)) if f == 0 else ())})
            if (lad[0], y + 6, lad[1]) in o.cuts:
                for q in range(6): o.set(lad[0], y + q, lad[1], 'ladder', facing='east')
            for q in range(6): o.get(0, y + q, lad[1]) in ('light_blue_stained_glass',) and o.set(0, y + q, lad[1], 'white_concrete')
        for q in (1, 2, 3):
            for z in (-1, 0, 1):
                for x in range(8, 13): o.set(x, q, z, 'air')
        o.box(9, 4, -2, 13, 4, 2, 'smooth_quartz_slab', type='bottom'); o.set(13, 1, -2, 'quartz_pillar', axis='y'); o.set(13, 1, 2, 'quartz_pillar', axis='y')
        for z in (-2, 2): o.box(13, 1, z, 13, 3, z, 'quartz_pillar', axis='y')
        a.put(o, 60, L, s_ * 12, 1 if s_ > 0 else 3)
    pool(a, lambda x, z: math.hypot(x - 88, z) / 5.2 if math.hypot(x - 88, z) <= 5.2 else 1.5 if math.hypot(x - 88, z) < 6.4 else 9, 8, G, ((88, 0), (86, 3), (86, -3)), (88, 0))
    bed_(a, 98, -4, 101, 4, G, ((99, -2), (100, 2)), 6)
    a.box(61, L, -2, 65, L, 2, 'polished_andesite'); a.set(63, L, 0, 'chiseled_stone_bricks'); a.set(63, L + 1, 0, 'smithing_table')
    a.chest(80, G + 1, 0, 'west'); a.barrel(70, L + 1, 5); a.barrel(52, L + 1, -5); a.set(70, L + 1, -5, 'anvil', facing='north'); a.set(52, L + 1, 5, 'crafting_table')
    for x in range(44, 74):  # a paved band leads to the middle
        for z in (-3, 3): a.get(x, L, z) and a.set(x, L, z, 'gray_concrete' if x % 4 else 'sea_lantern')
    a.seats = []
    scatter(a, g, [car('white_concrete'), parasol('smooth_quartz', 'prismarine_brick'), planter('azalea', 'fern', 'flowering_azalea'), kiosk('light_blue', 'melon', 'cake'), car('red_concrete', 6), lounger, sculpture, bench('jungle'), car('yellow_concrete'), parasol('smooth_quartz', 'waxed_cut_copper'), leafball('azalea_leaves', 'flowering_azalea_leaves')], 24, 22, STONE, 1, lambda x, z: abs(z) > 4 or x > 94)
    edge(a, g, 33, lambda x, z: abs(z) < 6); fringe(a, g, ['azalea_leaves', 'moss_block', 'flowering_azalea_leaves'], 34, .25)
    for i in (0, 2): m.stamp(a, 0, 0, i)

    # ---- the plaza in the middle ----
    shape = lambda x, z: (abs(x) / 33) ** 3.2 + (abs(z) / 38) ** 3.2 + .05 * noise(x, 0, z, 6, 3)
    g = land(m, 40, shape, G, BASE, 9, .5, .1, 0, None, 5)
    for i in (0, 2):
        o = Map(); o.b.update({(x, G, z): ('stone', ()) for x, z in g})
        bed_(o, -26, 25, -12, 29, G, ((-23, 27), (-18, 27), (-14, 27)), 8); bed_(o, 12, 25, 26, 29, G, ((14, 27), (19, 27), (24, 27)), 8)
        bed_(o, 26, 8, 29, 20, G, ((27, 11), (28, 17)), 7); bed_(o, 26, -20, 29, -8, G, ((28, -11), (27, -17)), 7)
        benches(o, G, (-23, 24, 'north'), (-17, 24, 'north'), (14, 24, 'north'), (20, 24, 'north'), (25, 12, 'west'), (25, -15, 'west'))
        lamps(o, G, (10, 23), (-10, 23), (25, 5), (25, -5), (6, 34), (-6, 34))
        pool(o, lambda x, z: 1 if abs(x) <= 13 - (abs(z - 18) > 2) * 2 and abs(z - 18) <= 2 + (abs(x) < 5) else 1.5 if abs(x) <= 14 and abs(z - 18) <= 3 + (abs(x) < 7) else 9, 26, G, ((-9, 18), (0, 18), (9, 18)))
        o.set(31, G, 0, 'smooth_stone')
        for (x, y, z), v in list(o.b.items()):
            if v[0] == 'stone' and y == G: del o.b[x, y, z]
        m.stamp(o, 0, 0, i)
    for x, z in g:  # a star of darker stone around the tower
        d, w = math.hypot(x, z), math.atan2(z, x)
        if m.get(x, G + 1, z) is None and m.get(x, G, z) in ('andesite', 'stone', 'polished_andesite') and (14 < d <= 15.2 or 31.4 < d <= 32.4 or 15 < d < 32 and min(abs(x), abs(z)) in (3, 3)): m.set(x, G, z, 'gray_concrete' if d < 31 else 'light_gray_concrete')
    scatter(m, g, [parasol('smooth_quartz', 'prismarine_brick'), planter('azalea', 'fern', 'flowering_azalea'), car('white_concrete'), leafball('azalea_leaves', 'flowering_azalea_leaves'), sculpture, kiosk('cyan', 'pumpkin', 'cake'), bench('jungle'), car('blue_concrete', 6), planter('pink_tulip', 'white_tulip', 'allium')], 26, 23, STONE, 1, lambda x, z: math.hypot(x, z) > 16 and abs(x) > 3 and abs(z) > 3)
    edge(m, g, 35, lambda x, z: abs(z) < 6 or abs(x) < 4); fringe(m, g, ['azalea_leaves', 'moss_block', 'flowering_azalea_leaves'], 36, .25)
    # the tower: a round core and three wings that end one after another in a spiral
    ARMS = [math.radians(30), math.radians(150), math.radians(270)]
    LEN = [(11.8, 10.2, 8.4, 6.6, 4.6, 2.8), (11.8, 9.8, 7.6, 5.6, 3.8, 1.8), (11.8, 9.0, 7.0, 5.0, 3.2, 1.0)]
    TOP = [(12, 30, 48, 66, 78, 90), (18, 36, 54, 72, 84, 90), (24, 42, 60, 72, 84, 96)]
    def inside(x, z, y):
        core = 4.6 if y < 60 else 3.8 if y < 78 else 2.9 if y < 90 else 1.9 if y < 98 else 1.1
        if y <= 98 and math.hypot(x, z) <= core: return True
        for w, ls, ts in zip(ARMS, LEN, TOP):
            u, v = x * math.cos(w) + z * math.sin(w), -x * math.sin(w) + z * math.cos(w)
            l = next((l for l, t in zip(ls, ts) if y <= t), 0)
            wide = 3.4 if l > 7 else 2.8 if l > 4 else 2.1
            if l and u > 0 and (u <= l - wide and abs(v) <= wide or math.hypot(u - l + wide, v) <= wide): return True
        return False
    R = range(-13, 14)
    for y in range(1, 99):
        now, up = {(x, z) for x in R for z in R if inside(x, z, y)}, {(x, z) for x in R for z in R if inside(x, z, y + 1)}
        for x, z in now:
            wall = any((x + i, z + j) not in now for i, j in DIRS.values())
            slab = y % 6 == 0
            if (x, z) not in up: v = 'light_gray_concrete' if wall else 'smooth_stone'
            elif wall: v = 'polished_deepslate' if y <= 4 and hash01(x, y, z) < .9 else 'light_gray_concrete' if (x * 2 + z) % 3 == 0 else 'stone' if y % 18 in (0,) else 'tinted_glass' if y % 18 == 17 else 'gray_stained_glass_pane' if y % 6 in (2, 3, 4) and y < 90 else 'gray_stained_glass'
            elif slab: v = 'polished_andesite'
            elif y > 90: v = 'light_gray_concrete'
            else: v = 'air'
            m.set(x, G + y, z, v)
            if wall and slab and y % 12 == 0:  # fins that throw a shadow line
                for i, j in DIRS.values(): (x + i, z + j) not in now and m.set(x + i, G + y, z + j, 'smooth_stone_slab', type='top')
            if (x, z) not in up and wall: m.set(x, G + y + 1, z, 'smooth_stone_slab' if y > 80 else 'stone_brick_wall' if (x + z) % 2 else 'light_gray_stained_glass_pane')
    KINDS = ('office', 'lounge', 'library', 'bed', 'office', 'kitchen', 'lab', 'bed', 'lounge', 'music', 'office', 'store', 'bed', 'bath', 'living')
    for f in range(0, 15):
        y = f * 6 + 1
        if y > 88: break
        cells = {(x, z) for x in R for z in R if (x, G + y, z) in m.cuts and (x, G + y, z) not in m.b}
        lad = {(0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)}
        door = {(x, z) for x, z in cells if f == 0 and abs(-x * math.sin(math.pi / 2) + z * 0) < 2 and z > 0} | ({(x, z) for x, z in cells if abs(z) < 2 or abs(x) < 2} if f == 0 else set())
        fit(m, cells - {(0, 0)}, G + y, 5, KINDS[f], glass, f * 3 + 1, ('chest', 'barrel') if f == 2 else ('barrel',) if f in (6, 10) else ('chest',) if f == 13 else (), lad | door, .6)
        for i in range(3):  # a second light in every wing
            q = max(2, next((l for l, t in zip(LEN[i], TOP[i]) if y <= t), 0) - 3.5); x, z = round(q * math.cos(ARMS[i])), round(q * math.sin(ARMS[i]))
            if m.get(x, G + y + 5, z) == 'polished_andesite' and q > 2: m.set(x, G + y + 5, z, 'sea_lantern')
        m.set(0, G + y, 0, 'air')
        if (0, z) and y + 6 <= 90:
            for q in range(6): m.set(0, G + y + q, 0, 'light_gray_concrete'); m.set(1, G + y + q, 0, 'ladder', facing='east')
    for (dx, dz) in ((0, 1), (1, 0), (-1, 0), (0, -1)):  # doors at all four sides, with a canopy
        k = max(q for q in range(1, 13) if m.get(dx * q, G + 1, dz * q)) if any(m.get(dx * q, G + 1, dz * q) for q in range(1, 13)) else 5
        for q in range(2, 13):
            for w in (-1, 0, 1):
                for h in (1, 2, 3):
                    x, z = dx * q + dz * w, dz * q + dx * w
                    if (x, G + h, z) in m.b and m.get(x, G + h, z) in ('gray_stained_glass', 'light_gray_concrete', 'polished_deepslate', 'tinted_glass', 'polished_andesite', 'gray_stained_glass_pane') and math.hypot(x, z) > 2: m.set(x, G + h, z, 'air')
        for w in range(-2, 3): m.free(dx * (k + 1) + dz * w, G + 4, dz * (k + 1) + dx * w, 'smooth_stone_slab', type='bottom'); m.free(dx * (k + 2) + dz * w, G + 4, dz * (k + 2) + dx * w, 'smooth_stone_slab', type='bottom')
    m.box(0, G + 99, 0, 0, G + 106, 0, 'light_gray_concrete'); m.box(0, G + 107, 0, 0, G + 112, 0, 'andesite_wall'); m.set(0, G + 113, 0, 'lightning_rod')
    for y in (99, 101): [m.free(i, G + y, j, 'smooth_stone_slab', type='bottom') for i, j in DIRS.values()]
    relief(m, ('andesite', 'stone'), ['stone', 'andesite'], G - 4, 51, .3)
    under(m, .025, 61, ('lantern', 'soul_lantern'), ('hanging_roots', 'cave_vines'), G - 5)
    m.set(3, G + 1, 0, 'enchanting_table'); m.set(3, G + 2, 0, 'air')
    for x, z, f in ((13, 13, 'west'), (-13, 13, 'east'), (13, -13, 'west'), (-13, -13, 'east')): m.set(x, G, z, 'chiseled_stone_bricks'); m.chest(x, G + 1, z, f)
    for x, z in ((14, 2), (-14, -2)): m.set(x, G, z, 'chiseled_stone_bricks'); m.barrel(x, G + 1, z)
    for x in (-32, 32): m.barrel(x, G + 1, 7) if m.get(x, G, 7) else None
    return m


# ---- Pirates: eight ships lie around a round fort that a kraken holds in its arms ----
def galleon():
    """A two-master along x with its bow at -x; the deck is at y 5."""
    m, L, W = Map(), 21, 5
    def half(x, y):
        t = (x + L) / (2 * L)
        k = min(1, (max(0, t) * 2.6)) ** .55 if t < .385 else 1 - .22 * max(0, t - .7) / .3
        return W * k * (.35 + .13 * min(5, y)) if y < 5 else W * k
    HULL = {0: 'dark_oak_planks', 1: 'spruce_planks', 2: 'oak_planks', 3: 'stripped_acacia_wood', 4: 'oak_planks', 5: 'spruce_planks'}
    for x in range(-L, L + 1):
        for y in range(0, 7):
            if x < -L + (5 - y) * 1.1 and y < 6: continue
            w = round(half(x, min(y, 5)))
            for z in range(-w, w + 1):
                lower = round(half(x, y - 1)) if y else 0
                edge = abs(z) == w or x == L or abs(z) >= round(half(x - 1, min(y, 5))) or y == 0
                if y == 6: abs(z) == w and m.set(x, y, z, 'spruce_trapdoor' if x % 2 else 'oak_trapdoor', facing='north' if z > 0 else 'south', open='true', half='bottom')
                elif y == 5: m.set(x, y, z, 'spruce_planks' if abs(z) == w else 'oak_planks' if (z + 9) % 3 else 'stripped_oak_wood')
                elif edge and y and abs(z) == w and w > lower and x < L: m.set(x, y, z, {1: 'spruce', 2: 'oak', 3: 'acacia', 4: 'oak'}[y] + '_stairs', facing='north' if z > 0 else 'south', half='top')
                elif edge: m.set(x, y, z, HULL[y])
                else: m.set(x, y, z, 'air')
            if y in (2, 5) and w > 1 and -L + 5 < x < L:  # wales
                for s in (-1, 1): m.free(x, y, s * (w + 1), 'spruce_slab' if y == 5 else 'dark_oak_slab', type='top')
        if x > -L + 3: m.set(x, -1, 0, 'dark_oak_slab' if x % 2 else 'dark_oak_planks', **({'type': 'top'} if x % 2 else {}))
    for x, y, z in sorted(m.cuts):
        if y <= 4 and any(p not in m.b and p not in m.cuts for p in ((x, y, z + 1), (x, y, z - 1), (x, y - 1, z), (x - 1, y, z), (x + 1, y, z))): m.set(x, y, z, HULL[y])
    for x in (-9, -5, -1, 3, 7):  # gun ports
        for s in (-1, 1):
            w = round(half(x, 4)); m.set(x, 4, s * w, 'black_concrete'); m.set(x, 4, s * (w + 1), 'polished_blackstone_button', face='wall', facing='south' if s > 0 else 'north', powered='false')
            m.set(x, 3, s * (w - 1), 'oak_planks'); m.set(x, 4, s * (w - 1), 'polished_blackstone')
            for q in (1, 2, 3): v = round(half(x + q, 4)); m.set(x + q, 4, s * (v + 1), 'spruce_trapdoor' if q % 2 else 'oak_trapdoor', facing='south' if s > 0 else 'north', open='true', half='top')
            v = round(half(x + 2, 3)); m.free(x + 2, 3, s * (v + 1), 'dark_oak_trapdoor', facing='south' if s > 0 else 'north', open='true', half='top')
    # the stern: cabin, two rows of windows, a gallery and lanterns
    for x in range(11, L + 1):
        w = round(half(x, 5))
        for z in range(-w, w + 1):
            for y in range(6, 11):
                wall = abs(z) == w or x in (11, L)
                if y == 10: m.set(x, y, z, 'spruce_planks' if wall else 'oak_planks')
                elif wall: m.set(x, y, z, 'stripped_spruce_log' if x in (11, L) and abs(z) == w else 'gray_stained_glass_pane' if y in (7, 8) and (x == L and z % 2 or abs(z) == w and x % 3 == 0 and x not in (11, L)) else 'acacia_planks' if y == 9 else 'spruce_planks' if y == 6 else 'oak_planks')
                else: m.set(x, y, z, 'air')
            if abs(z) == w or x == L: m.set(x, 11, z, 'oak_fence'); (x + z) % 4 == 0 and m.set(x, 12, z, 'oak_slab', type='bottom')
        for s in (-1, 1): m.free(x, 10, s * (w + 1), 'dark_oak_stairs', facing='north' if s > 0 else 'south', half='top'); m.free(x, 6, s * (w + 1), 'spruce_slab', type='bottom')
    w = round(half(L, 5))
    for z in range(-w, w + 1):
        m.set(L + 1, 6, z, 'dark_oak_stairs', facing='west', half='top'); m.set(L + 1, 10, z, 'dark_oak_stairs', facing='west', half='top')
        if abs(z) in (1, 3): m.set(L, 3, z, 'gray_stained_glass_pane'); m.set(L, 2, z, 'gray_stained_glass_pane')
        m.set(L + 1, 1, z, 'spruce_stairs', facing='west', half='top') if abs(z) < 3 else None
    for z in (-w, w): m.set(L + 1, 7, z, 'oak_fence'); m.set(L + 1, 8, z, 'lantern', hanging='false')
    m.set(L + 1, 8, 0, 'wither_skeleton_wall_skull', facing='east'); m.box(L + 1, 0, 0, L + 1, 5, 0, 'dark_oak_fence')
    for y in (6, 7): m.set(11, y, 0, 'spruce_door', facing='east', half='lower' if y == 6 else 'upper', hinge='left')
    for i in range(5): m.set(10 - i + 0, 10 - i, 3, 'spruce_stairs', facing='east') if i < 5 else None; m.box(10 - i, 6, 3, 10 - i, 9 - i, 3, 'oak_planks') if i < 4 else None
    m.set(11, 11, 3, 'air'); m.set(11, 12, 3, 'air')
    st = Style('oak_planks', 'oak_planks', 'spruce_log', 'oak_planks', 'spruce', wood='spruce', colors=('red', 'black'))
    fit(m, [(x, z) for x in range(12, L) for z in range(-3, 4)], 6, 4, 'library', st, 4, ('chest',), {(12, 0), (13, 0), (12, 1), (12, -1)}, .7)
    m.set(17, 6, 0, 'spruce_fence'); m.set(17, 7, 0, 'red_carpet'); m.set(18, 6, 0, 'dark_oak_stairs', facing='east')
    # masts with furled sails, tops, shrouds and stays
    for mx, h, yards in ((-7, 25, (11, 17, 22)), (6, 21, (10, 15, 19))):
        m.box(mx, 1, 0, mx, 6 + h, 0, 'stripped_spruce_log'); m.box(mx, 7 + h, 0, mx, 9 + h, 0, 'dark_oak_fence')
        for i, y in enumerate(yards):
            r = 7 - i * 2
            m.box(mx - 1, 5 + y, -r, mx - 1, 5 + y, r, 'spruce_log', axis='z')
            for z in range(-r + 1, r):
                if z: m.set(mx - 1, 4 + y, z, 'white_wool' if z % 3 else 'light_gray_wool'); (z % 3) and hash01(z, y) < .55 and m.set(mx - 1, 3 + y, z, 'white_wool' if i == 0 else 'white_wool')
            m.set(mx - 1, 5 + y, r + 1, 'oak_fence'); m.set(mx - 1, 5 + y, -r - 1, 'oak_fence')
        y = 5 + yards[1] + 2  # the top
        for a in (-1, 0, 1):
            for b in (-1, 0, 1): (a or b) and m.set(mx + a, y, b, 'spruce_slab', type='top'); (a or b) and m.set(mx + a, y + 1, b, 'spruce_trapdoor', facing='north' if b > 0 else 'south' if b < 0 else 'west' if a > 0 else 'east', open='true', half='bottom')
        m.set(mx, y + 1, 0, 'stripped_spruce_log')
        for s in (-1, 1):  # shrouds
            w = round(half(mx, 5)) + 1
            m.box(mx - 2, 5, s * w, mx + 2, 5, s * w, 'dark_oak_planks'); m.box(mx - 1, 4, s * w, mx + 1, 4, s * w, 'dark_oak_stairs', facing='north' if s > 0 else 'south', half='top')
            for q in range(6, y):
                z = s * round(w - (w - 1) * (q - 5) / (y - 5)); k = 2 if q < 10 else 1
                for a in range(-k, k + 1): m.free(mx + a, q, z, 'dark_oak_fence')
        c = 'orange' if mx < 0 else 'white'  # pennants
        for i in range(1, 5): m.set(mx + i, 8 + h - (i > 2), 0, c + '_wool'); i < 3 and m.set(mx + i, 7 + h, 0, c + '_wool')
    m.line((-L + 1, 7, 0), (-L - 9, 13, 0), 'stripped_spruce_log', axis='x')  # the bowsprit and its stays
    for i in range(0, 15): m.free(-L - 8 + i * 1.15, 13 + i, 0, 'white_wool' if 2 < i < 12 and i % 5 else 'dark_oak_fence'); (3 < i < 11) and m.free(-L - 8 + i * 1.15, 12 + i, 0, 'white_wool'); (5 < i < 10) and m.free(-L - 8 + i * 1.15, 11 + i, 0, 'light_gray_wool')
    m.box(-L - 5, 11, -2, -L - 5, 11, 2, 'spruce_slab', type='bottom')
    m.set(-L - 1, 5, 0, 'spruce_stairs', facing='east', half='top'); m.set(-L - 2, 6, 0, 'waxed_cut_copper_stairs', facing='east', half='top'); m.set(-L - 1, 6, 0, 'waxed_cut_copper'); m.set(-L - 2, 7, 0, 'carved_pumpkin', facing='west')  # the figurehead
    for s in (-1, 1):  # anchors
        w = round(half(-15, 5)) + 1
        m.set(-15, 5, s * w, 'polished_deepslate'); [m.set(-15, q, s * w, 'iron_chain', axis='y') for q in (2, 3, 4)]; m.set(-15, 1, s * w, 'polished_deepslate_wall'); m.set(-15, 0, s * w, 'polished_deepslate'); m.set(-14, 0, s * w, 'polished_deepslate_wall'); m.set(-16, 0, s * w, 'polished_deepslate_wall')
    # on deck
    m.box(-13, 5, -1, -12, 5, 1, 'iron_trapdoor', half='top', open='false', facing='north'); m.set(-14, 6, 0, 'dark_oak_log', axis='z'); m.set(-14, 7, 0, 'oak_fence'); m.set(-14, 6, 1, 'dark_oak_log', axis='z'); m.set(-14, 6, -1, 'dark_oak_log', axis='z')
    m.barrel(-11, 6, 3); m.barrel(8, 6, -3); m.set(8, 6, -2, 'spruce_planks'); m.set(9, 6, -3, 'hay_block'); m.set(-11, 6, -3, 'composter')
    for s in (-1, 1):
        for x in (-4, 3): m.set(x, 6, s * 4, 'polished_blackstone_wall'); m.set(x, 6, s * 3, 'polished_blackstone'); m.set(x + 1, 6, s * 3, 'polished_blackstone_slab', type='bottom')
    m.set(13, 11, 0, 'dark_oak_fence'); m.set(13, 12, 0, 'spruce_trapdoor', facing='west', open='true', half='bottom'); m.set(20, 11, 0, 'spruce_planks'); m.set(20, 12, 0, 'lantern', hanging='false')
    # below deck
    m.set(4, 5, 1, 'air')
    for y in range(1, 6): m.set(4, y, 1, 'ladder', facing='west'); m.set(5, y, 1, 'oak_log', axis='y')
    for x in range(-12, 18, 5): m.set(x, 4, 0, 'lantern', hanging='true') if m.get(x, 5, 0) else None
    for x, z, k in ((-10, 0, 'barrel'), (9, 1, 'spruce_planks'), (9, 0, 'hay_block'), (10, 1, 'melon'), (12, -1, 'spruce_planks'), (12, 1, 'decorated_pot'), (-4, 1, 'spruce_planks'), (-4, 0, 'composter'), (14, 0, 'crafting_table'), (0, -1, 'hay_block'), (15, 1, 'bookshelf')): m.get(x, 1, z) is None and m.get(x, 0, z) and m.set(x, 1, z, k)
    m.seats.append((0, 15, 0))
    deck = {(x, z): 5 for x in range(-13, 10) for z in range(-4, 5)}
    scatter(m, deck, [mess, ropes, shot, crates('oak', 'hay_block'), ropes, shot], 7, 21, ('oak_planks', 'stripped_oak_wood'), 0)
    for x in range(-12, 11, 2):  # shields and lines along the rail
        for s in (-1, 1):
            w = round(half(x, 5))
            if m.get(x, 6, s * w) and m.get(x, 7, s * w) is None and x % 6 == 0: m.set(x, 6, s * w, 'spruce_log', axis='y'); m.set(x, 7, s * w, 'lantern', hanging='false')
    for x in (13, 16, 19):  # lit windows under a small eave, and flower boxes
        for s, f in ((1, 'south'), (-1, 'north')): m.free(x, 9, s * (round(half(x, 5)) + 1), 'dark_oak_trapdoor', facing=f, open='false', half='top')
    for z in (-2, 0, 2): m.free(L + 1, 9, z, 'waxed_cut_copper_slab', type='top')
    flags(m, (6, 23, 0), (20, 13, 0), ('red', 'yellow', 'white', 'black'), .5)
    return m


def pirates():
    G = 62
    PLANK = lambda x, y, z: ('oak_planks', 'spruce_planks', 'oak_planks', 'jungle_planks')[int(math.degrees(math.atan2(z, x)) // 11.25) % 4]
    m = Map()
    ship = galleon()
    s = Map(); s.put(ship, 61, G - 4, 21)
    octo(m, s, ({}, {'orange_wool': 'red_wool', 'stripped_acacia_wood': 'red_terracotta', 'acacia_stairs': 'mangrove_stairs', 'acacia_planks': 'mangrove_planks'}))

    a = Map()  # beaches with a lagoon on the diagonals
    SAND = [(1, mix('sand', 8, 'smooth_sandstone', 1)), (2, ['sand', 'sandstone', 'clay']), (2, ['clay', 'sandstone', 'light_gray_terracotta']), (99, ['stone', 'andesite', 'stone', 'mossy_cobblestone'])]
    BEACH = ('sand', 'smooth_sandstone', 'sandstone', 'red_sand')
    shape = lambda x, z: min(circle(24, 24, 11, .16, 4)(x, z), circle(30, 20, 6, .2, 5)(x, z), circle(19, 31, 6, .2, 6)(x, z))
    g = land(a, 20, shape, G, SAND, 10, .5, .4, 5, lambda x, z, t: 1.8 * max(0, 1 - math.hypot(x - 21, z - 22) / 8) + .5 * noise(x, 0, z, 5, 3), 6, (26, 26))
    water = lambda x, z: math.hypot((x - 30), (z - 29)) / (4.6 + .8 * noise(x, 0, z, 3, 4))
    for x in range(21, 40):
        for z in range(20, 40):
            v = water(x, z)
            if v <= 1.35:
                for q in range(1, 5): a.set(x, G + q, z, 'air')
                a.box(x, G - 4, z, x, G - 1, z, 'sandstone'); a.set(x, G, z, 'smooth_sandstone' if hash01(x, z) < .3 else 'sand')
            if v <= 1:
                a.set(x, G, z, 'water'); a.set(x, G - 1, z, 'water' if v < .75 else 'sand'); a.set(x, G - 2, z, pick(['sand', 'clay', 'light_blue_concrete', 'sand'], x, 0, z))
                if v < .7 and hash01(z, x) < .3: a.set(x, G - 1, z, ('seagrass', 'tube_coral', 'seagrass', 'fire_coral', 'brain_coral')[int(hash01(x, z, 4) * 5)])
    paint(a, g, ['smooth_sandstone', 'sandstone', 'sand'], lambda x, z: noise(x, 0, z, 4, 8) > .4)
    top = lambda x, z: a.top(x, z) + 1
    palm(a, 20, top(20, 20), 20, 11, (3, -2), 'oak_log', 'acacia_leaves', 5); palm(a, 25, top(25, 18), 18, 8, (2, -2), 'oak_log', 'acacia_leaves', 4); palm(a, 18, top(18, 29), 29, 9, (-2, 3), 'oak_log', 'acacia_leaves', 4)
    o = Map(); boat('spruce')(o); a.put(o, 30, G, 30, 1)
    o = Map()  # the bow of an old wreck
    for i in range(7):
        w = min(3, 1 + i * .6)
        for q in range(0, 4):
            for s_ in (-1, 1): hash01(i, q, s_) < .8 and o.set(i, q, s_ * round(w * (.4 + .2 * q)), ('dark_oak_planks', 'spruce_planks', 'oak_planks')[q % 3])
        i % 2 == 0 and o.set(i, 4, round(w), 'spruce_fence')
    o.line((0, 3, 0), (-3, 6, 0), 'stripped_spruce_log', axis='x'); a.put(o, 24, G, 32, 1)
    a.chest(22, top(22, 25), 25, 'west'); a.set(22, top(22, 25) - 1, 25, 'red_sand')
    for x, z in ((21, 25), (23, 25), (22, 24), (22, 26)): a.set(x, top(x, z) - 1, z, 'red_terracotta')
    camp_ = Map(); camp(camp_); a.put(camp_, 29, g[29, 19], 19, 0)
    a.barrel(33, top(33, 19), 19); a.barrel(17, top(17, 33), 33)
    scatter(a, g, [tiki, castle, crab, torch, nets, crates('jungle', 'melon'), rock('granite', 'andesite'), crab, mess, trunk('oak', 'brown_carpet')], 12, 22, BEACH, 0)
    fringe(a, g, ['smooth_sandstone', 'sand', 'acacia_leaves'], 32, .2, 3)
    a.plants(g, .16, ['short_dry_grass', 'tall_dry_grass', 'dead_bush', 'short_dry_grass'], 3); boulder(a, g, 31, 16, 1.4, ['andesite', 'granite', 'stone']); boulder(a, g, 15, 30, 1.4, ['granite', 'andesite'])
    e = land(a, 5, circle(47, 0, 5, .25, 6), G, SAND, 8, .5, .4, 4, lambda x, z, t: 1.2 * (t < .5), 2, (47, 0))  # one palm on a rock between the bows
    palm(a, 48, G + 2, 0, 9, (2, 1.5), 'oak_log', 'acacia_leaves', 4); a.barrel(46, a.top(46, 2) + 1, 2); a.plants(e, .3, ['short_dry_grass', 'tall_dry_grass'], 5)
    bridge(a, (15, G, 15), (18, G, 18), 'spruce', .3, 3, .1)
    for i in range(10): t = i / 9; a.set(17 + 25 * t, G - 2.4 * math.sin(math.pi * t), 0, 'spruce_slab', type='top') if hash01(i, 5) > .25 else None  # the rest of a plank bridge
    quad(m, a)

    # the fort: a round deck on piles, a palisade with four gates and a watchtower
    for x in range(-18, 19):
        for z in range(-18, 19):
            d = math.hypot(x, z)
            if d > 17.6: continue
            deg = math.degrees(math.atan2(z, x)) % 90
            gate = min(deg, 90 - deg) < 12 or abs(deg - 45) < 9
            m.set(x, G, z, 'spruce_planks' if d > 16.6 else 'dark_oak_planks' if abs(d - 10.5) < .55 or min(abs(x), abs(z)) == 0 and d > 4 else pick(PLANK, x, 0, z))
            if d > 16.6: m.set(x, G - 1, z, 'spruce_planks')
            if 15.4 < d <= 16.7 and not gate: h = 3 + int(hash01(x, z, 3) * 2.2); m.box(x, G + 1, z, x, G + h, z, 'stripped_spruce_wood' if (x + z) % 2 else 'spruce_wood'); m.set(x, G + h + 1, z, 'spruce_fence' if hash01(x, z, 5) < .4 else 'spruce_slab', **({} if hash01(x, z, 5) < .4 else {'type': 'bottom'}))
            if 13.6 < d <= 15.4 and not gate: m.set(x, G + 3, z, 'oak_slab', type='top')
    for i in range(16):
        w = (i + .5) * math.pi / 8; x, z = 16.2 * math.cos(w), 16.2 * math.sin(w)
        if i % 2 == 0 or True: m.line((x, G - 1, z), (x * .82, G - 9 - i % 3 * 2, z * .82), 'stripped_oak_log')
        m.line((x * .82, G - 9, z * .82), (x * .55, G - 1, z * .55), 'spruce_log')
    for i in range(4):  # gate posts, cannons on the walk, tables with loot
        o = Map()
        for z in (-4, 4): o.box(16, G + 1, z, 16, G + 6, z, 'oak_log'); o.set(16, G + 7, z, 'lantern', hanging='false'); o.set(15, G + 6, z, 'oak_stairs', facing='east', half='top')
        o.box(16, G + 7, -3, 16, G + 7, 3, 'stripped_oak_log', axis='z'); o.set(16, G + 6, 0, 'iron_chain', axis='y'); o.set(16, G + 5, 0, 'lantern', hanging='true'); o.set(16, G + 8, 0, 'skeleton_skull', rotation=4)
        for z in (-2, -1, 1, 2): o.set(16, G + 6, z, ('red_wool', 'black_wool')[abs(z) - 1])
        o.chest(12, G + 1, 5, 'west'); o.set(12, G + 1, 6, 'spruce_planks'); o.set(12, G + 2, 6, 'lantern', hanging='false'); o.set(13, G + 1, 5, 'stripped_oak_log', axis='z')
        o.barrel(5, G + 1, 12); o.set(6, G + 1, 12, 'oak_planks'); o.set(6, G + 2, 12, 'red_carpet')
        k = Map(); cannon(k); o.put(k, 13, G, -6, 2)
        o.set(13, G + 1, 7, 'ladder', facing='west')
        m.stamp(o, 0, 0, i)
    scatter(m, {(x, z): G for x in range(-13, 14) for z in range(-13, 14) if 4.5 < math.hypot(x, z) < 13.4 and min(abs(x), abs(z)) > 1}, [mess, shot, crates('spruce'), ropes, torch, nets, mess, crates('oak', 'melon'), cart('oak', 'hay_block', 'coal_block', 'decorated_pot')], 17, 23, ('oak_planks', 'spruce_planks', 'jungle_planks', 'dark_oak_planks'), 0)
    for i in range(4): o = Map(); flags(o, (2, G + 12, 2), (11, G + 7, 11), ('red', 'white', 'black', 'orange'), .8); o.box(11, G + 1, 11, 11, G + 7, 11, 'stripped_spruce_log'); o.set(11, G + 8, 11, 'lantern', hanging='false'); m.stamp(o, 0, 0, i)
    # the watchtower
    T = 13
    for x, z in ((-2, -2), (2, -2), (2, 2), (-2, 2)): m.box(x, G + 1, z, x, G + T, z, 'stripped_spruce_log'); m.set(x, G + T + 2, z, 'spruce_fence'); m.set(x, G + T + 3, z, 'spruce_fence')
    for y in (5, 9): steps(m, -2, -2, 2, 2, G + y, 'spruce', 'top'); [m.set(x, G + y, z, 'stripped_spruce_log') for x in (-2, 2) for z in (-2, 2)]
    for x in range(-3, 4):
        for z in range(-3, 4):
            m.set(x, G + T, z, 'oak_planks' if max(abs(x), abs(z)) < 3 else 'spruce_planks')
            if max(abs(x), abs(z)) == 3: m.set(x, G + T + 1, z, 'spruce_trapdoor', facing=('north' if z > 0 else 'south') if abs(z) == 3 else 'west' if x > 0 else 'east', open='true', half='bottom')
    for x, z in ((-2, -2), (2, -2), (2, 2), (-2, 2)): m.set(x, G + T + 1, z, 'spruce_fence')
    m.box(0, G + 1, 0, 0, G + T + 9, 0, 'stripped_oak_log')
    for y in range(1, T + 1): m.set(1, G + y, 0, 'ladder', facing='east')
    hip(m, -3, -3, 3, 3, G + T + 4, 'dark_oak'); m.box(0, G + T + 4, 0, 0, G + T + 11, 0, 'stripped_oak_log')
    for i in range(1, 7):
        for q in range(4): m.set(-i, G + T + 11 - q - (i > 3), 0, 'white_wool' if (i, q) in ((2, 1), (3, 2), (4, 1), (3, 1), (2, 2), (4, 0)) else 'black_wool')
    m.barrel(-2, G + T + 1, 0); m.set(-1, G + 1, 0, 'enchanting_table'); m.set(0, G + 1, 1, 'smithing_table'); m.set(0, G + 1, -1, 'anvil', facing='north')
    # the kraken: its head hangs below the fort, eight arms reach around it
    SKIN = ['purple_terracotta', 'magenta_terracotta', 'purple_terracotta', 'purple_concrete', 'blue_terracotta']
    m.ball(0, G - 13, 0, 7.5, 9, 7.5, SKIN); m.ball(0, G - 6, 0, 5, 3, 5, SKIN)
    for i in range(4):
        w = i * math.pi / 2 + .785
        m.ball(6.3 * math.cos(w), G - 12, 6.3 * math.sin(w), 2, 2, 2, 'yellow_concrete'); m.ball(7.7 * math.cos(w), G - 12, 7.7 * math.sin(w), 1.1, 1.5, 1.1, 'black_concrete')
    for i in range(8):
        w, high = (i + .5) * math.pi / 4, 9 if i % 2 else 5
        for k in range(0, 121):
            t = k / 120
            if t < .45: q = t / .45; r, y, o_ = 5 + 15.5 * math.sin(q * math.pi / 2), G - 9 - 3 * math.sin(q * math.pi) + 6 * q * q, 0
            elif t < .8: q = (t - .45) / .35; r, y, o_ = 20.5 + 1.2 * math.sin(q * math.pi), G - 3 + (high + 3) * q, q * .22
            else: q = (t - .8) / .2; r, y, o_ = 20.5 - 3.3 * math.sin(q * math.pi * .95), G + high + 2.6 * math.sin(q * math.pi) * (1 - q * .3) - 1.2 * q, .22 + q * .12
            c = 2.1 - 1.5 * t
            x, z = r * math.cos(w + o_), r * math.sin(w + o_)
            m.ball(x, y, z, c, c, c, SKIN)
            if k % 9 == 4 and .1 < t < .95: m.set(x - (c + .1) * math.cos(w), y + (c if t < .45 else 0), z - (c + .1) * math.sin(w), 'pink_terracotta')
    relief(m, ('andesite', 'stone', 'sandstone', 'mossy_cobblestone'), ['mossy_cobblestone', 'andesite', 'stone'], G - 5, 51)
    under(m, .05, 61, ('lantern',), ('hanging_roots', 'cave_vines', 'pointed_dripstone'), G - 6)
    ease(m, {'andesite': 'andesite', 'stone': 'stone', 'mossy_cobblestone': 'mossy_cobblestone', 'smooth_sandstone': 'smooth_sandstone', 'sand': 'smooth_sandstone', 'sandstone': 'sandstone', 'stripped_oak_log': 'oak', 'spruce_log': 'spruce'}, .4, .4)
    vines(m, .02, 3, ('stripped_oak_log', 'sandstone', 'stone', 'spruce_planks'))
    return m


# ---- Tribes: round meadows on bowls of coloured clay, each with a tent, totems and one big round tree ----
def tribes():
    G = 70
    CLAY = strata(['terracotta', 'terracotta', 'light_gray_terracotta', 'terracotta', 'orange_terracotta', 'red_terracotta', 'terracotta', 'light_gray_terracotta', 'orange_terracotta', 'white_terracotta', 'red_terracotta', 'terracotta', 'brown_terracotta'], 1.4, 2.6)
    def earth(x, y, z):  # pale and granite patches run across the bands
        v = noise(x, y, z, 8, 31)
        return 'white_terracotta' if v > .34 else 'granite' if v < -.5 else CLAY(x, y, z)
    BOWL = [(1, earth), (99, earth)]
    PLANTS = ['short_grass'] * 7 + ['fern'] * 7 + ['large_fern'] * 2 + ['bush', 'orange_tulip', 'poppy', 'dandelion', 'cornflower', 'wildflowers']
    LEAF = ['oak_leaves', 'birch_leaves', 'oak_leaves', 'oak_leaves']
    BLOOM = ['fern', 'orange_tulip', 'poppy', 'wildflowers', 'dandelion', 'cornflower']
    m = Map()

    def dwellings(o, cx, cz, y, *angles):
        """Small rooms cut into the clay below the rim, each with a balcony and a light."""
        for deg in angles:
            f = {0: 'east', 1: 'south', 2: 'west', 3: 'north'}[deg // 90 % 4]
            dx, dz = DIRS[f]; k = 0
            while o.get(cx + dx * (k + 1), y + 1, cz + dz * (k + 1)): k += 1
            at = lambda q, w: (cx + dx * (k - q) - dz * w, cz + dz * (k - q) + dx * w)
            for q in range(-1, 5):
                for w in (-1, 0, 1):
                    x, z = at(q, w)
                    if q >= 0: o.box(x, y + 1, z, x, y + 3, z, 'air') if q < 4 else o.box(x, y + 1, z, x, y + 3, z, 'terracotta'); o.set(x, y, z, 'spruce_planks')
                    else: o.set(x, y, z, 'spruce_slab', type='top'); w and o.set(x, y + 1, z, 'spruce_fence')
            for w in (-1, 1): x, z = at(0, w); o.box(x, y + 1, z, x, y + 3, z, 'stripped_spruce_log')
            for w in (-1, 0, 1): x, z = at(-1, w); o.set(x, y + 4, z, 'spruce_slab', type='bottom'); x, z = at(0, w); o.set(x, y + 4, z, 'stripped_spruce_wood')
            x, z = at(3, 0); o.set(x, y + 4, z, 'terracotta'); o.set(x, y + 3, z, 'lantern', hanging='true'); x, z = at(3, 1); o.set(x, y + 1, z, 'decorated_pot'); x, z = at(3, -1); o.set(x, y + 1, z, 'hay_block'); x, z = at(2, 0); o.set(x, y + 1, z, 'orange_carpet')

    def meadow(o, cx, cz, r, depth, seed):
        """Grass inside a rim of clay."""
        g = land(o, r + 2, circle(cx, cz, r, .04, seed), G, BOWL, depth, .55, .08, 0, None, seed, (cx, cz))
        for x, z in g:
            if math.hypot(x - cx, z - cz) < r - 1.4 + .6 * noise(x, 0, z, 3, seed): o.set(x, G, z, 'grass_block'); o.set(x, G - 1, z, 'coarse_dirt' if hash01(x, z) < .3 else 'dirt')
        return g

    def stones(o, x, z, h=2):
        o.box(x, G + 1, z, x, G + h, z, 'andesite'); o.set(x + 1, G + 1, z, 'stone'); o.set(x, G + 1, z + 1, 'oak_leaves'); o.set(x + 1, G + 1, z - 1, 'birch_leaves'); o.set(x, G + h + 1, z, 'andesite_slab', type='bottom')

    def roundtree(o, x, z, h, r):
        o.box(x, G + 1, z, x + 1, G + h, z + 1, 'oak_wood')
        for i, (a, b) in enumerate(((-1, 0), (2, 1), (0, 2), (1, -1))): o.box(x + a, G + 1, z + b, x + a, G + 1 + (i % 2), z + b, 'oak_wood')
        for i in range(5): w = i * 1.26; o.line((x + .5, G + h - 1, z + .5), (x + .5 + (r - 1.5) * math.cos(w), G + h + 2 + i % 3, z + .5 + (r - 1.5) * math.sin(w)), 'oak_log')
        o.ball(x + .5, G + h + r * .55, z + .5, r, r * .86, r, LEAF, lambda i, j, k: o.get(i, j, k) is None and hash01(i, j, k, 6) < .96 and (math.dist((i, j * 1.1, k), (x + .5, (G + h + r * .55) * 1.1, z + .5)) > r - 2.6))
        o.box(x, G + h, z, x, G + h + round(r), z, 'oak_log')

    def totem(o, x, z, faces, f='west', wings=True, base='stripped_spruce_wood'):
        """Carved heads on top of each other; faces: (block of the head, of the beak)."""
        dx, dz = DIRS[f]; sx, sz = abs(dz), abs(dx)
        o.box(x - sx, G + 1, z - sz, x + sx, G + 1, z + sz, base); o.set(x + dx, G + 1, z + dz, 'oak_stairs', facing=BACK[f])
        for i, (head, beak) in enumerate(faces):
            y = G + 2 + i * 3
            o.box(x - sx, y, z - sz, x + sx, y + 1, z + sz, head); o.set(x, y + 2, z, base)
            for s in (-1, 1):
                o.set(x + s * sx, y + 1, z + s * sz, 'white_terracotta'); o.set(x + s * sx + dx, y + 1, z + s * sz + dz, 'polished_blackstone_button', face='wall', facing=f, powered='false')
                o.set(x + s * sx, y + 2, z + s * sz, beak + '_stairs', facing={(1, 0): 'west', (-1, 0): 'east', (0, 1): 'north', (0, -1): 'south'}[s * sx, s * sz])
            o.set(x + dx, y, z + dz, beak + '_stairs', facing=BACK[f], half='top')
        if wings:
            y = G + 2 + (len(faces) - 1) * 3
            for s in (-1, 1):
                for q in range(2, 5): o.set(x + s * sx * q, y + (q > 2), z + s * sz * q, ('cyan_terracotta', 'orange_terracotta', 'white_terracotta')[q - 2] if q < 4 else 'oak_slab', **({'type': 'top'} if q == 4 else {})); q < 4 and o.set(x + s * sx * q, y + (q > 2) + 1, z + s * sz * q, 'acacia_slab', type='bottom')
        o.set(x, G + 2 + len(faces) * 3, z, 'oak_fence'); o.set(x, G + 3 + len(faces) * 3, z, 'orange_carpet')

    def tent(o, cx, cz, r, h, door, A, B, C, loot=(), seed=1):
        """A cone of cloth with a woven border, dark smoke flaps and poles that cross above it. door: angle in degrees."""
        for y in range(0, h + 1):
            rr = r * (1 - y / (h + 1.2)) ** .92
            for x in range(-r - 1, r + 2):
                for z in range(-r - 1, r + 2):
                    d, w = math.hypot(x, z), math.degrees(math.atan2(z, x))
                    if d > rr + .3: continue
                    turn = (w - door + 180) % 360 - 180
                    p = cx + x, G + 1 + y, cz + z
                    if d < rr - .75: o.set(*p, 'air'); continue
                    k = int((w + 180) / 22.5)
                    if abs(turn) < 90 / max(1, r - .6) * (1 - y / 9) and y < 4: o.set(*p, 'air'); continue
                    v = 'white_wool' if y > 0 else 'light_gray_wool'
                    if y == 1 and k % 2 or y == 2 and not k % 2: v = A + '_wool'
                    elif y == 3: v = B + '_wool' if k % 2 else 'white_terracotta'
                    elif y >= h * .62: v = C + '_wool' if y < h * .8 else B + '_wool'
                    elif y >= h * .5: v = A + '_wool' if k % 2 else C + '_wool'
                    o.set(*p, v)
        for i in range(8):  # poles
            w = i * math.pi / 4 + math.radians(door) + .39
            o.line((cx + (r + .8) * math.cos(w), G + 1, cz + (r + .8) * math.sin(w)), (cx + (r - .4) * math.cos(w), G + 3, cz + (r - .4) * math.sin(w)), 'spruce_fence' if i % 2 else 'oak_fence')
            o.set(cx + 1.4 * math.cos(w), G + h + 2, cz + 1.4 * math.sin(w), 'spruce_planks'); o.set(cx + 2 * math.cos(w), G + h + 3, cz + 2 * math.sin(w), 'oak_slab', type='bottom')
        o.set(cx, G + h + 1, cz, 'stripped_spruce_wood'); o.set(cx, G + h + 2, cz, 'stripped_spruce_wood')
        cells = {(cx + x, cz + z) for x in range(-r, r + 1) for z in range(-r, r + 1) if math.hypot(x, z) < r * (1 - 1 / (h + 1.2)) ** .92 - .75 and o.get(cx + x, G + 1, cz + z) is None}
        dx, dz = math.cos(math.radians(door)), math.sin(math.radians(door))
        free = {c for c in cells if (c[0] - cx) * dx + (c[1] - cz) * dz > -.6 and abs(-(c[0] - cx) * dz + (c[1] - cz) * dx) < 1.6} | {(cx, cz)}
        for x, z in cells: o.set(x, G, z, 'packed_mud' if hash01(x, z) < .6 else 'coarse_dirt')
        edge = sorted((c for c in cells if c not in free and any((c[0] + i, c[1] + j) not in cells for i, j in DIRS.values())), key=lambda c: math.atan2(c[1] - cz, c[0] - cx))
        stuff = [A + '_bed', 'decorated_pot', 'loom', 'hay_block', B + '_bed', 'barrel_', 'red_terracotta', 'jukebox', 'composter']
        for i, (x, z) in enumerate(edge):
            f = min(DIRS, key=lambda f: math.dist((x + DIRS[f][0], z + DIRS[f][1]), (cx, cz)))
            o.b.pop((x, G + 2, z), None) if o.get(x, G + 2, z) is None else None
            if i < len(loot): o.set(x, G + 1, z, loot[i], facing=f if loot[i] == 'chest' else 'up'); continue
            s = stuff[(i + seed) % len(stuff)]
            if s.endswith('_bed'): bed(s[:-4])(o, x, G + 1, z, f) if (x + DIRS[f][0], z + DIRS[f][1]) in cells else o.set(x, G + 1, z, s[:-4] + '_carpet')
            elif s == 'barrel_': o.set(x, G + 1, z, 'spruce_planks')
            else: o.set(x, G + 1, z, s)
        for x, z in cells: o.get(x, G + 1, z) is None and (x, z) != (cx, cz) and o.set(x, G + 1, z, (A if (x + z) % 2 else 'white') + '_carpet')
        o.set(cx, G, cz, 'terracotta'); o.set(cx, G + 1, cz, 'campfire', lit='true')

    def fire(o, x, z):
        o.set(x, G, z, 'packed_mud'); o.set(x, G + 1, z, 'campfire', lit='true')
        for i, (dx, dz) in enumerate(((2, 0), (0, 2), (-2, 0), (0, -2))):
            for k in (0, 1): o.set(x + dx + (k if dz else 0), G + 1, z + dz + (k if dx else 0), 'stripped_oak_log' if i % 2 else 'oak_log', axis='x' if dz else 'z')

    def hides(o, x, z, *c):
        """A frame where cloths dry."""
        for a in (0, 5): o.box(x, G + 1, z + a, x, G + 3, z + a, 'dark_oak_log')
        o.box(x, G + 4, z, x, G + 4, z + 5, 'stripped_dark_oak_log', axis='z')
        for a in range(1, 5): o.set(x, G + 3, z + a, c[a % len(c)] + '_wool'); a % 2 and o.set(x, G + 2, z + a, c[a % len(c)] + '_wool')

    def canoe(o, x, z, a, b):
        for k in (1, 6): o.set(x, G + 1, z + k, 'stripped_jungle_log'); o.set(x + 1, G + 1, z + k, 'jungle_fence')
        for k in range(0, 8):
            o.set(x, G + 2, z + k, a + '_slab' if 0 < k < 7 else a + '_stairs', **({'type': 'bottom'} if 0 < k < 7 else {'facing': 'south' if k == 0 else 'north', 'half': 'top'}))
            if 0 < k < 7:
                for s, f in ((-1, 'west'), (1, 'east')): o.set(x + s, G + 2, z + k, b + '_trapdoor', facing=f, open='true', half='bottom')

    s = Map()
    c = (58, 24)
    g = meadow(s, *c, 16, 21, 3)
    paint(s, g, ['coarse_dirt', 'rooted_dirt', 'coarse_dirt', 'packed_mud'], lambda x, z: way((43, 18), (54, 20), 1.3)(x, z) or way((52, 20), (50, 33), 1.2, 1)(x, z) or way((54, 20), (62, 14), 1.1)(x, z))
    tent(s, 64, 27, 6, 11, 200, 'red', 'black', 'light_blue', ('chest',), 2)
    roundtree(s, 56, 35, 6, 5.5)
    totem(s, 47, 27, (('red_terracotta', 'spruce'), ('cyan_terracotta', 'acacia')))
    fire(s, 53, 26); hides(s, 63, 11, 'white', 'red', 'black'); canoe(s, 49, 12, 'warped', 'warped')
    s.set(56, G + 1, 12, 'crafting_table'); s.set(57, G + 1, 12, 'spruce_planks'); s.set(57, G + 2, 12, 'decorated_pot'); s.set(48, G + 1, 23, 'anvil', facing='north')
    s.barrel(60, G + 1, 17); s.barrel(50, G + 1, 31)
    for x, z in ((71, 21), (55, 10), (68, 35), (45, 32)): s.get(x, G, z) and stones(s, x, z, 2 + x % 2)
    for x in range(66, 70):  # a bed of maize and pumpkins
        for z in range(14, 18): s.set(x, G, z, 'farmland' if (x, z) != (67, 15) else 'water', **({'moisture': 7} if (x, z) != (67, 15) else {})); (x, z) != (67, 15) and s.set(x, G + 1, z, 'wheat' if x % 2 else 'carrots', age=7)
    s.seats.append((56, G + 9, 20))
    flags(s, (47, G + 9, 27), (56, G + 9, 35), ('red', 'yellow', 'white', 'cyan'), 1.5)
    scatter(s, g, [pots, spears, weave('red', 'white'), rock('andesite', 'granite'), bones, crates('spruce'), torch, trunk('oak'), bench('spruce'), cart('spruce', 'hay_block', 'pumpkin', 'melon')], 11, 21)
    fringe(s, g, ['oak_leaves', 'moss_block', 'birch_leaves'], 31, .2, 3); patches(s, g, BLOOM, 41); dwellings(s, *c, G - 8, 0, 90, 180, 270)
    s.plants(g, .3, PLANTS, 3)
    octo(m, s, ({}, {'red_wool': 'yellow_wool', 'black_wool': 'brown_wool', 'light_blue_wool': 'orange_wool', 'red_carpet': 'yellow_carpet', 'red_bed': 'yellow_bed', 'black_bed': 'brown_bed', 'red_terracotta': 'red_terracotta', 'cyan_terracotta': 'yellow_terracotta'}))

    a = Map()
    g = meadow(a, 38, 0, 12, 15, 5)
    paint(a, g, ['coarse_dirt', 'rooted_dirt', 'coarse_dirt', 'packed_mud'], lambda x, z: way((27, 0), (49, 0), 1.3, 1)(x, z) or math.hypot(x - 40, z) < 4.2 + noise(x, 0, z, 3, 2))
    totem(a, 42, 0, (('orange_terracotta', 'mangrove'), ('cyan_terracotta', 'birch'), ('red_terracotta', 'spruce'), ('white_terracotta', 'acacia')))
    a.chest(39, G + 1, 0, 'west'); a.barrel(35, G + 1, 8); a.barrel(40, G + 1, -8); a.set(38, G + 1, 4, 'smithing_table'); a.set(38, G + 1, -4, 'anvil', facing='north')
    for z in (-3, 3): a.set(41, G + 1, z, 'soul_campfire' if z < 0 else 'campfire', lit='true')
    o = Map(); drums(o); a.put(o, 34, G, -4)
    roundtree(a, 43, 7, 4, 3.8)
    stones(a, 32, 5, 3); stones(a, 45, -6, 2); stones(a, 36, -9, 2)
    scatter(a, g, [spears, pots, bones, torch, weave('orange', 'white'), rock('granite', 'andesite'), drums, pebbles('granite')], 8, 22, gap=0)
    fringe(a, g, ['oak_leaves', 'moss_block', 'birch_leaves'], 32, .2, 3); patches(a, g, BLOOM, 42); dwellings(a, 38, 0, G - 7, 90, 270)
    a.plants(g, .32, PLANTS, 5)
    e = land(a, 6, circle(33, 33, 6, .1, 6), G - 2, [(1, 'grass_block'), (1, 'dirt'), (99, earth)], 10, .55, .1, 0, None, 4, (33, 33))
    a.barrel(34, G - 1, 34); a.box(31, G - 1, 35, 31, G + 3, 35, 'dark_oak_log'); a.set(31, G + 4, 35, 'jack_o_lantern', facing='north'); a.set(31, G + 3, 34, 'orange_wool'); a.set(31, G + 2, 34, 'white_wool'); a.set(35, G - 1, 31, 'andesite'); a.plants(e, .4, PLANTS, 7)
    quad(m, a, ({}, {'orange_terracotta': 'yellow_terracotta'}))

    # the meeting place: the great tent, open on four sides, and four banners
    g = meadow(m, 0, 0, 19, 24, 7)
    paint(m, g, ['coarse_dirt', 'rooted_dirt', 'packed_mud', 'coarse_dirt'], lambda x, z: 7 < math.hypot(x, z) < 11.5 + 1.6 * noise(x, 0, z, 3, 2) or min(abs(x), abs(z)) < 1.6 + .6 * noise(x, 0, z, 2, 6))
    H, R = 17, 7
    for y in range(0, H + 1):
        rr = R * (1 - y / (H + 1.4)) ** 1.15 + .5
        for x in range(-9, 10):
            for z in range(-9, 10):
                d, w = math.hypot(x, z), math.degrees(math.atan2(z, x))
                if d > rr + .3 or d < rr - .8: continue
                off = abs((w + 45) % 90 - 45)
                if y < 5 and min(abs(x), abs(z)) < 2.2 - (y == 4): continue
                k = int((w + 180) / 15)
                v = 'white_wool' if y < 6 else 'light_blue_wool' if y < 9 else 'cyan_wool' if y < 10 else 'orange_wool' if y < 14 else 'orange_terracotta'
                if y in (2, 4) and k % 2: v = 'red_wool'
                elif y == 3: v = 'black_wool' if k % 2 else 'yellow_wool'
                elif y == 0: v = 'light_gray_wool'
                elif y == 7 and k % 3 == 0: v = 'gray_wool'
                elif y == 11 and k % 2: v = 'yellow_wool'
                m.set(x, G + 1 + y, z, v)
    for i in range(8):
        w = i * math.pi / 4 + .39
        m.line((8.4 * math.cos(w), G + 1, 8.4 * math.sin(w)), (6.2 * math.cos(w), G + 6, 6.2 * math.sin(w)), 'spruce_log'); m.set(6.6 * math.cos(w), G + 7, 6.6 * math.sin(w), 'spruce_fence')
        m.line((.8 * math.cos(w), G + H + 1, .8 * math.sin(w)), (2.8 * math.cos(w), G + H + 5, 2.8 * math.sin(w)), 'stripped_spruce_wood')
    m.box(0, G + H - 1, 0, 0, G + H + 4, 0, 'stripped_spruce_wood')
    for x in range(-5, 6):
        for z in range(-5, 6):
            d = math.hypot(x, z)
            if d < 5.8: m.set(x, G, z, 'packed_mud' if d > 1 else 'terracotta')
            if 2 < d < 5.3 and min(abs(x), abs(z)) > 1: m.set(x, G + 1, z, ('red', 'orange', 'white')[int(d) % 3] + '_carpet')
    m.set(0, G + 1, 0, 'enchanting_table'); m.set(0, G + H - 2, 0, 'iron_chain', axis='y'); m.set(0, G + H - 3, 0, 'iron_chain', axis='y'); m.set(0, G + H - 4, 0, 'lantern', hanging='true')
    for i in range(4):
        o = Map(); o.b[13, G, 5] = ('grass_block', ())
        o.set(3, G + 1, 4, 'decorated_pot'); o.set(4, G + 1, 3, 'hay_block'); o.set(4, G + 2, 3, 'red_carpet')
        o.chest(12, G + 1, 0, 'west')
        o.box(12, G + 1, 12, 12, G + 7, 12, 'dark_oak_log'); o.set(12, G + 8, 12, 'dark_oak_fence'); o.set(12, G + 9, 12, 'soul_lantern' if i % 2 else 'lantern', hanging='false')
        for q in range(4): o.set(11, G + 7 - q, 12, ('orange_wool', 'white_wool', 'cyan_wool', 'red_wool')[(q + i) % 4]); q < 3 and o.set(10, G + 7 - q, 12, ('orange_wool', 'white_wool', 'cyan_wool', 'red_wool')[(q + i) % 4])
        o.barrel(9, G + 1, 12); stones(o, 14, 8, 3)
        for z in (-3, 3): o.set(17, G + 1, z, 'dark_oak_fence'); o.set(17, G + 2, z, 'dark_oak_fence'); o.set(17, G + 3, z, 'jack_o_lantern', facing='west')
        if i % 2: d_ = Map(); drums(d_); o.put(d_, 13, G, -8)
        else: o.set(13, G + 1, -8, 'stripped_oak_log', axis='z'); o.set(13, G + 1, -7, 'stripped_oak_log', axis='z'); o.set(13, G + 1, -9, 'oak_log', axis='z')
        m.stamp(o, 0, 0, i)
    for i in range(4): o = Map(); flags(o, (2, G + 15, 2), (12, G + 8, 12), ('red', 'yellow', 'white', 'cyan', 'orange'), .8); m.stamp(o, 0, 0, i)
    scatter(m, g, [pots, spears, torch, weave('cyan', 'white'), bones, bench('spruce'), drums, crates('spruce'), weave('red', 'yellow'), rock('andesite', 'granite')], 14, 23, ('grass_block', 'coarse_dirt', 'rooted_dirt', 'packed_mud'), 0, lambda x, z: min(abs(x), abs(z)) > 2 and math.hypot(x, z) > 9.5)
    fringe(m, g, ['oak_leaves', 'moss_block', 'birch_leaves'], 33, .2, 3); patches(m, g, BLOOM, 43); dwellings(m, 0, 0, G - 9, 0, 90, 180, 270)
    m.plants(g, .3, PLANTS, 9)
    for i in range(4):  # ropes with planks from the middle to the four sides, broken
        o = Map(); bridge(o, (19, G, 0), (26, G, 0), 'spruce', .5, 2, .3); m.stamp(o, 0, 0, i)
    CLAYS = ('terracotta', 'light_gray_terracotta', 'orange_terracotta', 'red_terracotta', 'white_terracotta', 'brown_terracotta', 'granite')
    relief(m, CLAYS, earth, G - 3, 51, .3)
    under(m, .045, 61, ('lantern',), ('hanging_roots', 'cave_vines', 'hanging_roots'), G - 7)
    ease(m, {'andesite': 'andesite', 'granite': 'granite', 'oak_wood': 'oak'}, .6, .5)
    return m


# ---- Lyra: a floating ring, wing-shaped gardens and a stone lyre as tall as a house ----
def lyra():
    G = 72
    ROCK = veins('stone', 'andesite', .3)
    TURF = [(1, 'grass_block'), (1, ['dirt', 'coarse_dirt', 'dirt']), (99, ROCK)]
    WALK = mix('stone_bricks', 5, 'cobblestone', 1, 'mossy_stone_bricks', 2, 'andesite', 2, 'cracked_stone_bricks', 1)
    LEAF = ['jungle_leaves', 'jungle_leaves', 'oak_leaves', 'jungle_leaves']
    PLANTS = ['short_grass'] * 9 + ['fern'] * 3 + ['azure_bluet', 'cornflower', 'allium', 'bush', 'oxeye_daisy', 'wildflowers']
    BLOOM = ['allium', 'cornflower', 'azure_bluet', 'wildflowers', 'oxeye_daisy', 'pink_petals']
    m = Map()

    def column(o, x, z, y, h, broken=False):
        o.set(x, y, z, 'chiseled_stone_bricks'); o.box(x, y + 1, z, x, y + h, z, 'quartz_pillar' if h % 2 else 'stone_bricks', **({'axis': 'y'} if h % 2 else {}))
        for d, (i, j) in DIRS.items():
            o.set(x + i, y, z + j, 'stone_brick_stairs', facing=BACK[d]); broken or o.set(x + i, y + h, z + j, 'stone_brick_stairs', facing=BACK[d], half='top')
        o.set(x, y + h + 1, z, 'stone_brick_slab', type='bottom')

    # the ring
    R = 57
    r_ = Map(); g = {}
    for x in range(-63, 64):
        for z in range(-63, 64):
            d = math.hypot(x, z)
            if abs(d - R) > 4.4: continue
            w = math.atan2(z, x); y = G + (1 if abs((math.degrees(w) + 360) % 45 - 22.5) < 6 else 0)
            rim = abs(d - R) > 3.4
            for yy in range(y - round(7 * (1 - (d - R) ** 2 / 26) ** .5 + .6 * noise(x, 0, z, 3, 3)), y + 1): m.set(x, yy, z, ROCK(x, yy, z) if yy < y - 1 or rim else 'dirt' if yy < y else 'grass_block')
            if rim: hash01(x, z, 3) < .22 and m.set(x, y + 1, z, 'cobblestone_wall' if hash01(z, x) < .4 else 'stone_brick_slab' if hash01(z, x) < .75 else 'mossy_stone_brick_slab', **({} if hash01(z, x) < .4 else {'type': 'bottom'}))
            else: g[x, z] = y
    paint(m, g, WALK, lambda x, z: abs(math.hypot(x, z) - R + .7 * noise(x, 0, z, 5, 4)) < 1.1 and noise(x, 0, z, 4, 9) > .12)
    s = Map()
    sx, sz = round(R * math.cos(math.pi / 8)), round(R * math.sin(math.pi / 8)); y = G + 1  # one start: a small round temple open to the sky
    for i in range(-5, 6):
        for k in range(-5, 6):
            d = math.hypot(i, k); x, z = sx + i, sz + k
            if d <= 5.2: s.box(x, y - 4, z, x, y - 1, z, ROCK) if d < 4.4 else s.box(x, y - 1, z, x, y - 1, z, 'stone'); s.set(x, y, z, 'smooth_stone' if d < 1.5 else 'chiseled_stone_bricks' if 2.4 < d < 3.3 and (i == 0 or k == 0) else WALK(x, y, z) if d < 4.6 else 'stone_brick_slab', **({'type': 'top'} if d >= 4.6 else {}))
    for i in range(6):
        w = i * math.pi / 3 + .39 + .26
        x, z = round(sx + 4.3 * math.cos(w)), round(sz + 4.3 * math.sin(w))
        if i == 3: continue
        h = (5, 3, 5, 0, 5, 2)[i]; s.box(x, y, z, x, y + h, z, 'stone_bricks'); s.set(x, y + 1, z, 'chiseled_stone_bricks'); s.set(x, y + h + 1, z, 'stone_brick_slab' if h > 3 else 'mossy_stone_brick_slab', type='bottom')
        if h == 5: s.set(x, y + h, z, 'chiseled_stone_bricks')
    s.chest(sx + 3, y + 1, sz + 1, 'west'); s.barrel(sx + 1, y + 1, sz + 3); s.barrel(sx - 1, y + 1, sz - 4) ; s.set(sx + 2, y + 1, sz + 3, 'crafting_table')
    s.set(sx + 3, y + 1, sz, 'stone_brick_stairs', facing='east', half='top'); s.set(sx + 3, y + 2, sz, 'potted_azure_bluet')
    s.seats.append((sx, y + 9, sz))
    octo(m, s)
    for i in range(8):  # between the starts: star stones, and lamps on the inner edge
        w = i * math.pi / 4; x, z = round(R * math.cos(w)), round(R * math.sin(w))
        for a_ in range(-2, 3):
            for b_ in range(-2, 3):
                if abs(a_) + abs(b_) <= 2: m.set(x + a_, G, z + b_, 'chiseled_stone_bricks' if a_ == b_ == 0 else WALK(x + a_, G, z + b_))
        if i % 2: m.box(x, G + 1, z, x, G + 2, z, 'chiseled_stone_bricks'); m.set(x, G + 3, z, 'pearlescent_froglight', axis='y'); m.set(x, G + 4, z, 'stone_brick_slab', type='bottom'); m.barrel(*(lambda p: (p[0], G + 1, p[1]))((x + (2 if x > 0 else -2) * -1, z)))
        else:
            m.set(x, G + 1, z, 'anvil', facing='north' if i % 4 else 'east'); m.set(x, G, z, 'smooth_stone')
    o = Map()  # the ring between the starts, one eighth that is copied like the starts are
    scatter(m, g, [statue, bench('spruce'), ruin(3, 'stone_bricks', 'mossy_stone_brick'), basin, leafball('azalea_leaves', 'flowering_azalea_leaves'), glowstone, trunk('spruce'), pebbles('mossy_cobblestone')], 7, 21, ('grass_block', 'stone_bricks', 'mossy_stone_bricks', 'andesite'), 0, lambda x, z: 3 < math.degrees(math.atan2(z, x)) < 42 and math.hypot(x - sx, z - sz) > 7, o)
    octo(m, o); fringe(m, g, LEAF + ['moss_block'], 31, .1, 5); patches(m, g, BLOOM, 41); m.plants(g, .3, PLANTS, 12)
    # the wings: four gardens between ring and middle, on the diagonals
    a = Map()
    def wing(x, z):
        u, v = (x + z) / math.sqrt(2), (z - x) / math.sqrt(2)
        w = math.atan2(v, u); d = math.hypot(u, v)
        lo, hi = 28.5 + 5 * (abs(w) / .5) ** 2, 46.5 - 6 * (abs(w) / .5) ** 3
        return max(abs(w) / .5, abs(d - (lo + hi) / 2) / max(.5, (hi - lo) / 2 + .8 * noise(x, 0, z, 4, 5)))
    g = land(a, 47, wing, G - 1, TURF, 8, .5, .25, 0, lambda x, z, t: .8 * noise(x, 0, z, 7, 4) + .3, 6)
    paint(a, g, WALK, lambda x, z: way((19, 19), (32, 32), 1.3)(x, z) or way((36, 16), (16, 36), 1.1, 0)(x, z) and noise(x, 0, z, 4, 9) > -.4)
    t = lambda x, z: a.top(x, z) + 1
    for x, z, h, b_ in ((38, 19, 5, False), (19, 38, 5, False), (31, 18, 2, True), (18, 31, 3, True)): (x, z) in g and column(a, x, z, g[x, z] + 1, h, b_)
    bent(a, 34, t(34, 24), 24, 10, (4, -4), 'spruce_wood', LEAF, 4.6, .7, 2, 3); bent(a, 23, t(23, 34), 34, 8, (-4, 3), 'jungle_wood', LEAF, 4, .6, 4, 2)
    y = t(28, 28) - 1  # an observatory stone: a stepped base with an orrery of copper
    a.disc(28, y, 28, 3.3, WALK); a.disc(28, y + 1, 28, 2.3, 'stone_brick_slab'); a.box(28, y + 1, 28, 28, y + 2, 28, 'chiseled_stone_bricks'); a.box(28, y + 3, 28, 28, y + 5, 28, 'waxed_oxidized_copper'); a.set(28, y + 6, 28, 'ochre_froglight', axis='y')
    for k in range(16):
        w = k * math.pi / 8
        if k % 8 != 3: a.free(28 + 3 * math.cos(w), y + 6 + 1.6 * math.sin(w), 28 + 3 * math.sin(w), 'waxed_weathered_cut_copper')
    a.chest(27, y + 1, 25, 'north'); a.set(25, y + 1, 27, 'smithing_table'); a.set(31, y + 1, 28, 'lectern', facing='east')
    a.set(30, t(30, 21), 21, 'stripped_spruce_wood', axis='x'); a.set(31, t(31, 21), 21, 'stripped_spruce_wood', axis='x'); boulder(a, g, 31, 34, 1.4, ['stone', 'andesite']); boulder(a, g, 26, 22, 1.2, ['andesite', 'stone'])
    scatter(a, g, [statue, leafball('azalea_leaves', 'flowering_azalea_leaves'), basin, bench('spruce'), glowstone, ruin(3, 'stone_bricks', 'mossy_stone_brick'), planter('allium', 'cornflower', 'allium'), pebbles('mossy_cobblestone')], 11, 22, gap=0)
    fringe(a, g, LEAF + ['moss_block'], 32, .1, 5); patches(a, g, BLOOM, 42)
    a.plants(g, .4, PLANTS, 4)
    e = land(a, 7, circle(38, 0, 5.8, .14, 6), G - 1, TURF, 9, .5, .3, 3, lambda x, z, t: 1.5 * (1 - t), 5, (38, 0))  # an islet with a tree on each axis
    bent(a, 39, a.top(39, 0) + 1, 0, 11, (3, 3), 'jungle_wood', LEAF, 4.8, .8, 3, 3); a.barrel(36, a.top(36, -3) + 1, -3); a.barrel(37, a.top(37, 4) + 1, 4); a.plants(e, .4, PLANTS, 6)
    bridge(a, (24, G, 0), (31, G, 0), 'stone_brick', -.6, 3, .12); bridge(a, (44, G, 0), (53, G, 0), 'spruce', .7, 2, .25)
    bridge(a, (32, G, 33), (38, G, 38), 'cobblestone', .2, 2, .3)
    quad(m, a)
    # the middle: a round lawn, eight paths and a dais with the lyre
    B = G - 1
    g = land(m, 27, circle(0, 0, 24, .05, 8), B, TURF, 24, .5, .14, 0, lambda x, z, t: -.6 * (t > .9), 7)
    paint(m, g, WALK, lambda x, z: 10 < math.hypot(x, z) and (min(abs(x), abs(z)) < 1.3 or abs(abs(x) - abs(z)) < 1.2))
    paint(m, g, ['coarse_dirt', 'podzol', 'rooted_dirt'], lambda x, z: 20 < math.hypot(x, z) and noise(x, 0, z, 4, 5) > .4)
    m.disc(0, B, 0, 10.4, 'stone_bricks'); m.disc(0, B, 0, 8.4, lambda x, y, z: 'polished_andesite' if (x + z) % 2 else 'smooth_stone'); m.disc(0, B, 0, 3, 'chiseled_stone_bricks', 2)
    m.disc(0, B + 1, 0, 9.4, lambda x, y, z: 'air' if min(abs(x), abs(z)) < 2 else 'stone_bricks', 8.3)
    for i in range(12):
        w = (i + .5) * math.pi / 6; x, z = round(8.9 * math.cos(w)), round(8.9 * math.sin(w))
        if min(abs(x), abs(z)) < 2: continue
        m.set(x, B + 1, z, 'chiseled_stone_bricks'); m.set(x, B + 2, z, 'ochre_froglight' if i % 3 == 1 else 'potted_flowering_azalea_bush' if i % 3 else 'stone_brick_wall', **({'axis': 'y'} if i % 3 == 1 else {}))
    # the constellation Lyra as lights in the lawn
    for x, z in ((14, -5), (12, -9), (15, -10), (9, -13), (6, -15)): m.set(x, B, z, 'pearlescent_froglight', axis='y')
    # the lyre faces both ways along x
    V = 0
    HORN = ['stripped_spruce_wood', 'spruce_wood', 'stripped_spruce_wood', 'stripped_dark_oak_wood']
    m.box(-1, B + 1, -5, 1, B + 1, 5, 'polished_andesite'); m.box(0, B + 2, -4, 0, B + 2, 4, 'chiseled_stone_bricks')
    for z in range(-5, 6): m.set(-2, B + 1, z, 'stone_brick_stairs', facing='east'); m.set(2, B + 1, z, 'stone_brick_stairs', facing='west')
    for y in range(3, 9):  # the sound box
        half = 4.9 - .16 * (y - 4.5) ** 2
        for z in range(-6, 7):
            if abs(z) <= half:
                for x in (-1, 0, 1): (x == 0 or abs(z) <= half - .8) and m.set(x, B + y, z, 'stripped_spruce_wood' if x == 0 or abs(z) > half - 1.8 or y in (3, 8) else 'waxed_cut_copper' if math.hypot(z, y - 5.5) < 1.6 else 'acacia_planks')
    for k in range(0, 101):  # the two arms
        t_ = k / 100
        z = 3.6 + 4.6 * math.sin(min(1, t_ * 1.25) * math.pi * .85) - 1.2 * t_ + (3.4 * max(0, t_ - .72) / .28 * (t_ > .72)) * .9; y = 7.5 + 15.5 * t_
        for s_ in (-1, 1): m.ball(0, B + y, s_ * z, 1.05 - .35 * t_, 1, 1.35 - .6 * t_, HORN)
    for s_ in (-1, 1):  # scrolls and copper bands
        m.ball(0, B + 24, s_ * 7, .6, 1.2, 1.2, 'waxed_copper_block'); m.set(0, B + 25, s_ * 5, 'waxed_cut_copper_slab', type='top'); m.set(0, B + 24, s_ * 5, 'waxed_copper_block')
    m.box(0, B + 19, -6, 0, B + 19, 6, 'stripped_dark_oak_log', axis='z'); m.box(0, B + 20, -5, 0, B + 20, 5, 'waxed_cut_copper_slab', type='bottom')
    for z in range(-3, 4):
        for y in range(9, 19): z % 2 and m.set(0, B + y, z, 'iron_chain', axis='y')
    m.set(-4, B + 1, 0, 'enchanting_table'); m.set(4, B + 1, 0, 'lectern', facing='east')
    for x, z, f in ((13, 3, 'west'), (-13, -3, 'east'), (3, 13, 'north'), (-3, -13, 'south')): m.chest(x, g[x, z] + 1, z, f)
    for x, z in ((10, 10), (-10, 10), (10, -10), (-10, -10)): column(m, x + (x > 0) * 1 - (x < 0), z + (z > 0) - (z < 0), B + 1, 5 if x * z > 0 else 3, x * z < 0); m.barrel(x + (2 if x < 0 else -2), B + 1, z)
    for i in range(4):  # low garden walls and benches
        o = Map()
        for k in range(6, 14): o.b[k, B + 1, round(math.sqrt(max(0, 20.5 ** 2 - k * k)))] = ('stone_brick_wall' if k % 4 else 'chiseled_stone_bricks', ())
        benchz = 15
        for k in (5, 6, 7): o.set(k, B + 1, benchz, 'spruce_stairs', facing='south')
        m.stamp(o, 0, 0, i)
    clump(m, 15, B + 2, 13, 1.9, ['azalea_leaves', 'flowering_azalea_leaves'], 3); clump(m, -16, B + 2, 12, 1.8, ['flowering_azalea_leaves', 'azalea_leaves'], 5); clump(m, -14, B + 2, -14, 1.9, ['azalea_leaves', 'oak_leaves'], 7)
    for i in range(4): o = Map(); pergola(o); t_ = Map(); t_.put(o, 17, B, 0); m.stamp(t_, 0, 0, i)
    scatter(m, g, [statue, planter('allium', 'azure_bluet', 'cornflower'), leafball('azalea_leaves', 'flowering_azalea_leaves'), basin, glowstone, bench('spruce'), ruin(4, 'stone_bricks', 'mossy_stone_brick')], 15, 23, within=lambda x, z: math.hypot(x, z) > 11.5)
    fringe(m, g, LEAF + ['moss_block'], 33, .1, 5); patches(m, g, BLOOM, 43)
    m.plants(g, .36, PLANTS, 8)
    relief(m, ('andesite', 'stone'), ['stone', 'andesite', 'mossy_cobblestone'], G - 4, 51, .28)
    under(m, .04, 61, ('lantern',), ('hanging_roots', 'cave_vines', 'hanging_roots'), G - 5)
    ease(m, {'stone': 'stone', 'andesite': 'andesite', 'stone_bricks': 'stone_brick', 'mossy_stone_bricks': 'mossy_stone_brick', 'cobblestone': 'cobblestone', 'spruce_wood': 'spruce', 'jungle_wood': 'jungle'}, .6, .25)
    vines(m, .015, 5, ('stone', 'andesite', 'stone_bricks'))
    return m


MAPS = dict(overgrown=overgrown, peaks=peaks, dubai=dubai, fox=fox, pirates=pirates, tribes=tribes, lyra=lyra)
HARD = {'iron_block', 'gold_block', 'diamond_block', 'obsidian', 'bedrock'}


def check(name, m):
    """The rules SkyMap expects; returns a summary or raises."""
    assert len(m.seats) == 8, 'starts'
    boxes = [(p, n) for p, (n, _) in m.b.items() if n in ('chest', 'barrel')]
    per, tiers = [0] * 8, {1: 0, 2: 0, 3: 0}
    for (x, y, z), _ in boxes:
        d, i = min((math.hypot(x - s[0], z - s[2]), i) for i, s in enumerate(m.seats))
        t = 1 if d <= 13 else 3 if max(abs(x), abs(z)) <= 14 else 2
        tiers[t] += 1
        if t == 1: per[i] += 1
        up = m.get(x, y + 1, z)
        assert m.get(x, y - 1, z), f'{name}: container in the air at {x, y, z}'
        assert up is None or any(s in up for s in ('slab', 'stairs', 'leaves', 'carpet', 'lantern')), f'{name}: {up} on the container at {x, y, z}'
    assert len(set(per)) == 1 and per[0] >= 2, f'{name}: containers per start {per}'
    for x, y, z in m.seats:
        for a in (-1, 0, 1):
            for c in (-1, 0, 1):
                assert m.top(x + a, z + c, y + 60) is not None, f'{name}: void under start {x, z}'
                assert not any(m.get(x + a, y + q, z + c) for q in range(-1, 60)), f'{name}: start {x, y, z} is blocked'
    floor = min(y for (x, y, z), _ in boxes if max(abs(x), abs(z)) <= 14) - 1
    drops = sum(1 for x in range(-10, 11) for z in range(-10, 11) if x * x + z * z <= 100 and (t := m.top(x, z)) and abs(t - floor) <= 2)
    assert drops > 20, f'{name}: {drops} places for the lootdrop'
    assert not HARD & {n for n, _ in m.b.values()}
    return f'{name}: {len(m.b)} blocks, containers {tiers}, {per[0]} per start, {drops} lootdrop spots, y {min(p[1] for p in m.b)}..{max(p[1] for p in m.b)}'


def write(m, out):
    b = dict(m.b)
    for x, y, z in m.seats:
        b[x, y, z] = ('structure_void', ())
    h, low = max(max(abs(x), abs(z)) for x, _, z in b), min(p[1] for p in b)
    tall = max(p[1] for p in b) - low + 1
    text = lambda s: struct.pack('>H', len(s.encode())) + s.encode()
    tag = lambda t, n, v: bytes([t]) + text(n) + v
    ints = lambda l: b'\x03' + struct.pack('>i', len(l)) + b''.join(struct.pack('>i', v) for v in l)
    pal, rows = {}, []
    for (x, y, z), k in sorted(b.items(), key=lambda e: (e[0][1], e[0][0], e[0][2])):
        if 'leaves' in k[0]: k = (k[0], (('persistent', 'true'),))
        rows.append(tag(3, 'state', struct.pack('>i', pal.setdefault(k, len(pal)))) + tag(9, 'pos', ints([x + h, y - low, z + h])) + b'\0')
    states = b''.join(tag(8, 'Name', text('minecraft:' + n)) + (tag(10, 'Properties', b''.join(tag(8, a, text(str(v))) for a, v in pr) + b'\0') if pr else b'') + b'\0' for n, pr in pal)
    data = b'\x0a' + text('') + tag(3, 'DataVersion', struct.pack('>i', 4671)) + tag(9, 'size', ints([2 * h + 1, tall, 2 * h + 1])) \
        + tag(9, 'palette', b'\x0a' + struct.pack('>i', len(pal)) + states) + tag(9, 'blocks', b'\x0a' + struct.pack('>i', len(rows)) + b''.join(rows)) + tag(9, 'entities', b'\0' + struct.pack('>i', 0)) + b'\0'
    with open(out, 'wb') as f: f.write(gzip.compress(data, mtime=0))
    return h, low


def build(name):
    m = MAPS[name]()
    for (x, y, z), (n, _) in list(m.b.items()):  # plants the game would drop at once
        ground = m.b.get((x, y - 1, z), ('air', None))[0]
        if n in ('pink_petals', 'dead_bush') and (ground.endswith('_slab') or ground in ('air', 'granite')): del m.b[x, y, z]
    m.connect()
    return m


if __name__ == '__main__':
    os.makedirs(sys.argv[1], exist_ok=True)
    for name in sys.argv[2:] or MAPS:
        m = build(name)
        print(check(name, m))
        write(m, os.path.join(sys.argv[1], name + '.nbt'))
