"""What the wordless stories are drawn with: people whose hands and feet go where they are put, animals, things and places.

Everything returns SVG. A picture is 480 by 480, y grows downward, and a person or an animal stands on the point it is given.
"""
import math

INK = '#3A2A22'
CREAM, SAND, PAPER, WHITE = '#FBF1DD', '#E9D3A8', '#F7EAD0', '#FFFFFF'
TEAL, CLAY, GOLD, NAVY, ROSE, MINT, SKY, LEAF = '#3E8577', '#C8553D', '#E9B44C', '#34566B', '#DE8F7D', '#BFD8CF', '#CFE3EA', '#7FA65A'
PLUM, GREY, STONE, WOOD, DARKWOOD, NIGHT, WATER, GRASS = '#8B5A7C', '#9A9A97', '#C9C1B4', '#A8713F', '#7A4E2B', '#27384F', '#8FC1D4', '#A9C27A'
BROWN, TAN, DEEP = '#A86F47', '#C98F62', '#85563A'
BLACK, SILVER = '#2B2322', '#E4E2DC'

n = lambda v: f'{v:.1f}'.rstrip('0').rstrip('.')
def path(d, fill='none', w=3, ink=INK, more=''): return f'<path d="{d}" fill="{fill}" stroke="{ink}" stroke-width="{n(w)}" {more}/>'
def plain(d, fill, more=''): return f'<path d="{d}" fill="{fill}" stroke="none" {more}/>'
def poly(*pts, fill='none', w=3, ink=INK, close=True): return path('M' + 'L'.join(f'{n(x)},{n(y)}' for x, y in pts) + ('Z' if close else ''), fill, w, ink)
def line(*pts, ink=INK, w=3): return poly(*pts, ink=ink, w=w, close=False)
def oval(x, y, rx, ry=None, fill='none', w=3, ink=INK): return f'<ellipse cx="{n(x)}" cy="{n(y)}" rx="{n(rx)}" ry="{n(ry or rx)}" fill="{fill}" stroke="{ink}" stroke-width="{n(w)}"/>'
def dot(x, y, rx, ry=None, fill=INK): return f'<ellipse cx="{n(x)}" cy="{n(y)}" rx="{n(rx)}" ry="{n(ry or rx)}" fill="{fill}"/>'
def box(x, y, w, h, fill='none', r=0, ink=INK, line=3): return f'<rect x="{n(x)}" y="{n(y)}" width="{n(w)}" height="{n(h)}" rx="{r}" fill="{fill}" stroke="{ink}" stroke-width="{line}"/>'
def flat(x, y, w, h, fill, r=0, more=''): return f'<rect x="{n(x)}" y="{n(y)}" width="{n(w)}" height="{n(h)}" rx="{r}" fill="{fill}" {more}/>'
def at(x, y, *parts, s=1, turn=0, flip=False): return f'<g transform="translate({n(x)},{n(y)}) rotate({n(turn)}) scale({-s if flip else s:.3f},{s:.3f})">{"".join(parts)}</g>'
def limb(pts, fill, w):
    """A thick line with an outline."""
    d = 'M' + 'L'.join(f'{n(x)},{n(y)}' for x, y in pts)
    return path(d, w=w + 5.5) + path(d, w=w, ink=fill)

# ---- People.
def look(skin=BROWN, hair=BLACK, style='short', wear='kurta', top=TEAL, legs=CREAM, over=GOLD, extra='', s=1.0, big=1.0): return dict(skin=skin, hair=hair, style=style, wear=wear, top=top, legs=legs, over=over, extra=extra, s=s, big=big)

def _knee(a, b, u, v, pick):
    """Where the joint goes between [a] and [b], with bones [u] and [v]; and [b] itself, no further than they reach."""
    dx, dy = b[0] - a[0], b[1] - a[1]; far = math.hypot(dx, dy) or .01; reach = min(far, (u + v) * .995)
    b = (a[0] + dx * reach / far, a[1] + dy * reach / far); base = math.atan2(dy, dx)
    turn = math.acos(max(-1, min(1, (u * u + reach * reach - v * v) / (2 * u * reach))))
    return max(((a[0] + u * math.cos(base + k * turn), a[1] + u * math.sin(base + k * turn)) for k in (1, -1)), key=pick), b

MOUTH = {'happy': path('M2,11q8,9 15,0', w=2.6), 'grin': path('M1,10h17q-2,11 -9,11t-8,-11Z', WHITE, 2.4), 'sad': path('M4,17q6,-7 12,0', w=2.6), 'cry': path('M3,18q7,-9 14,0', w=2.6), 'calm': path('M4,13h11', w=2.6),
         'oh': oval(10, 15, 4.5, 6, '#7A3B32', 2.2), 'angry': path('M3,17q7,-6 14,0', w=2.8), 'worry': path('M3,16q4,-5 7,-1t7,-1', w=2.6), 'sleep': path('M6,14q4,3 8,0', w=2.4), 'shout': oval(10, 15, 7, 7.5, '#7A3B32', 2.4)}
def _face(mood):
    eyes = {'sleep': path('M0,-1q4,4 8,0M13,-1q4,4 8,0', w=2.4), 'grin': path('M0,0q4,-6 8,0M13,0q4,-6 8,0', w=2.6)}.get(mood, dot(4, -2, 2.8, 3.4) + dot(17, -2, 2.8, 3.4))
    if mood in ('oh', 'shout'): eyes = oval(4, -3, 4.6, 5.4, WHITE, 1.8) + dot(5, -2, 2.4) + oval(17, -3, 4.6, 5.4, WHITE, 1.8) + dot(18, -2, 2.4)
    brows = {'angry': 'M-2,-13l10,5M23,-13l-9,5', 'sad': 'M-1,-9l8,-4M22,-9l-8,-4', 'cry': 'M-1,-9l8,-4M22,-9l-8,-4', 'worry': 'M-1,-9l8,-4M22,-9l-8,-4', 'oh': 'M0,-13q4,-3 8,0M13,-13q4,-3 8,0'}.get(mood, 'M0,-10q4,-3 8,-1M13,-11q4,-2 8,1')
    tears = plain('M2,4q-5,9 0,10q5,-1 0,-10ZM19,4q-5,9 0,10q5,-1 0,-10Z', '#6FB3D6') if mood == 'cry' else ''
    return eyes + path(brows, w=2.4) + path('M11,1q6,6 -1,7', w=2) + MOUTH[mood] + tears

def _head(k, mood, back):
    skin, hair, st, x = k['skin'], k['hair'], k['style'], k['extra']; out = ''
    if st == 'braid': out += limb([(-20, 6), (-30, 30), (-27, 56)], hair, 9) + dot(-27, 60, 6, 4, k['over'])
    if st == 'pony': out += path('M-16,-14q-32,-2 -26,34q10,-2 16,-20Z', hair)
    if st == 'plaits': out += path('M-20,4q-22,4 -18,26q12,0 20,-16Z', hair) + path('M22,8q16,6 8,24q-10,-4 -12,-16Z', hair)
    if st == 'bun': out += oval(-25, -10, 13, 13, hair)
    if st == 'veil': out += path('M-8,-37C-46,-36 -42,18 -40,50L10,52C28,30 38,-34 -8,-37Z', k['over'])
    out += oval(0, 0, 27, 28.5, skin)
    if back: return out + (path('M-29,8C-36,-46 36,-46 29,8Q22,30 0,30T-29,8Z', k['over'] if st in ('veil', 'turban') else hair))
    out += _face(mood)
    if 'beard' in x: out += path('M-22,6C-22,40 18,46 25,14Q18,22 10,8Q-4,10 -10,2Z', hair, 2.6) + MOUTH['happy' if mood in ('happy', 'grin') else 'calm']
    if 'tash' in x: out += path('M10,8q-6,-4 -13,4q8,2 13,-1q6,3 12,-1q-6,-6 -12,-2Z', hair, 1.6)
    if st == 'bald': out += path('M-27,-2q-6,12 4,14q4,-8 1,-16Z', hair, 2.4)
    elif st == 'veil': out += path('M-26,14C-34,-32 14,-44 27,-8C14,-20 -8,-20 -14,6Z', k['over'])
    else: out += path('M-27,8C-37,-36 26,-48 28,-7C18,-17 6,-16 -6,-14C-8,-5 -13,-3 -15,8Z', hair)
    if st not in ('veil',): out += oval(-17, 5, 5.5, 7.5, skin, 2.6)
    if st == 'turban': out += path('M-31,-6C-40,-46 30,-54 32,-12Q0,-22 -31,-6Z', k['over']) + path('M-28,-14Q0,-34 28,-30M-22,-26Q0,-42 20,-42', w=2.2)
    if st == 'cap': out += path('M-27,-10L-23,-34Q2,-44 24,-34L28,-12Q0,-22 -27,-10Z', k['over'])
    if 'glasses' in x: out += oval(3, -1, 8, fill='none', w=2.4) + oval(20, -1, 8, fill='none', w=2.4) + path('M-6,-2h-9', w=2.4)
    if 'bindi' in x: out += dot(11, -13, 2.2, fill=CLAY)
    if st == 'plaits': out += dot(-24, 8, 5, fill=k['over'])
    return out

def person(k, x, y, pose='stand', d=1, mood='happy', a=None, b=None, lean=0, feet=None, back=False, seat=56, nod=0, turn=0, apart=False):
    """[k] is a look. (x, y) is the ground below the hips, [d] 1 for facing right and -1 for left. [a] is where the far hand is, [b] the near one.
    [seat] is how high they sit, and [turn] tips the whole figure over, as for lying down.
    [apart] keeps the legs of someone facing left from crossing; the first stories were drawn without it."""
    u = k['s']; w = k['wear']; long = w in ('sari', 'skirt'); hem = {'kurta': 52, 'kameez': 56, 'shirt': 8, 'vest': 8, 'frock': 40}.get(w, 0)
    hip = (x, y - 92 * u)
    f1, f2 = (x - 9 * u, y), (x + 11 * u, y)
    if pose == 'walk': f1, f2 = (x - 30 * u, y), (x + 30 * u, y)
    if pose == 'run': f1, f2, lean = (x - 58 * d * u, y - 26 * u), (x + 44 * d * u, y - 2 * u), lean or 14
    if pose == 'jump': f1, f2 = (x - 26 * u, y - 14 * u), (x + 26 * u, y - 4 * u)
    if pose == 'sit': hip = (x, y - seat * u); f1, f2 = (x + 44 * d * u, y), (x + 58 * d * u, y)
    if pose == 'floor': hip = (x, y - 16 * u)
    if pose == 'squat': hip = (x, y - 34 * u); f1, f2 = (x + 8 * d * u, y), (x + 24 * d * u, y)
    if apart and d < 0 and pose in ('stand', 'walk'): f1, f2 = f2, f1
    if feet: f1, f2 = feet
    t = math.radians(lean) * d; up = (math.sin(t), -math.cos(t)); right = (math.cos(t), math.sin(t))
    on = lambda px, py: (hip[0] + (px * right[0] + py * up[0]) * u, hip[1] + (px * right[1] + py * up[1]) * u)
    sh = on(0, 70); s1, s2 = on(15 * d, 64), on(-13 * d, 64)
    head = (sh[0] + 6 * d * u + up[0] * 33 * u * k['big'], sh[1] + up[1] * 33 * u * k['big'])
    skin, top, legs = k['skin'], k['top'], k['legs']; sleeve = k['top'] if w != 'vest' else skin
    a = a or (s1[0] + 10 * d * u, s1[1] + 66 * u); b = b or (s2[0] - 8 * d * u, s2[1] + 66 * u)
    out = ''
    def arm(s, h, back_arm=False):
        e, h = _knee(s, h, 35 * u, 35 * u, lambda p: p[1] - .6 * d * p[0]); mid = (e[0] + (h[0] - e[0]) * .72, e[1] + (h[1] - e[1]) * .72)
        half = (s[0] + (e[0] - s[0]) * .8, s[1] + (e[1] - s[1]) * .8)
        if w in ('sari', 'shirt', 'frock', 'skirt'): return limb([s, e, h], skin, 10 * u) + limb([s, half], sleeve if w != 'sari' else k['over'], 14 * u) + oval(*h, 7.5 * u, fill=skin, w=2.6)
        return limb([e, h], skin, 9.5 * u) + limb([s, e, mid], sleeve, 13 * u) + oval(*h, 7.5 * u, fill=skin, w=2.6)
    def shoe(f): return path(f'M{n(f[0]-8*u)},{n(f[1])}q0,{n(-11*u)} {n(8*u)},{n(-10*u)}q{n(5*u)},0 {n(14*d*u if d>0 else 6*u)},{n(10*u)}Z' if d > 0 else f'M{n(f[0]+8*u)},{n(f[1])}q0,{n(-11*u)} {n(-8*u)},{n(-10*u)}q{n(-5*u)},0 {n(-14*u)},{n(10*u)}Z', skin if 'bare' in k['extra'] else DARKWOOD, 2.6)
    def leg(f, off):
        h = (hip[0] + off * u, hip[1] + 4 * u); bone = 46 * u if pose not in ('stand', 'walk') or lean or feet else math.hypot(f[0] - h[0], f[1] - 5 * u - h[1]) / 2 * 1.004; kn, f = _knee(h, (f[0], f[1] - 5 * u), bone, bone, lambda p: d * p[0] - (.8 * p[1] if pose in ('sit', 'squat') else 0))
        short = 'shorts' in k['extra'] or w == 'frock'; g = (f[0], f[1] + 5 * u)
        return shoe(g) + (limb([h, kn, f], skin, 10 * u) + ('' if w == 'frock' else limb([h, kn], legs, 17 * u)) if short else limb([h, kn, f], legs, 15 * u))
    out += arm(s1, a)
    if pose == 'floor':
        c = top if w in ('sari', 'skirt', 'frock') else legs
        out += path(f'M{n(x-50*u)},{n(y-3*u)}Q{n(x-52*u)},{n(y-24*u)} {n(x-14*u)},{n(y-28*u)}H{n(x+14*u)}Q{n(x+52*u)},{n(y-24*u)} {n(x+50*u)},{n(y-3*u)}Q{n(x)},{n(y+5*u)} {n(x-50*u)},{n(y-3*u)}Z', c) + path(f'M{n(x-34*u)},{n(y-8*u)}Q{n(x)},{n(y-20*u)} {n(x+34*u)},{n(y-8*u)}', w=2.4)
    elif long:
        out += shoe(f1) + shoe(f2)
        if pose == 'sit':
            pts = [(hip[0] - 22 * d * u, hip[1] - 12 * u), (hip[0] + 50 * d * u, hip[1] - 14 * u), (max if d > 0 else min)([f1, f2])[0:1] + (y - 6 * u,), (hip[0] + 28 * d * u, y - 5 * u), (hip[0] + 22 * d * u, hip[1] + 18 * u), (hip[0] - 24 * d * u, hip[1] + 14 * u)]
            out += poly(*pts, fill=top)
        elif pose == 'squat': out += path(f'M{n(x-26*u)},{n(y-46*u)}Q{n(x+46*d*u)},{n(y-72*u)} {n(x+44*d*u)},{n(y-4*u)}H{n(x-26*d*u)}Z', top)
        else:
            lo, hi = min(f1[0], f2[0]) - 14 * u, max(f1[0], f2[0]) + 15 * u; bot = max(f1[1], f2[1]) - 5 * u; l, r = on(-19, 6), on(19, 6)
            out += path(f'M{n(l[0])},{n(l[1])}L{n(lo)},{n(bot)}Q{n(x)},{n(bot+6*u)} {n(hi)},{n(bot)}L{n(r[0])},{n(r[1])}Z', top) + path(f'M{n(x+4*d*u)},{n(hip[1]+6*u)}Q{n(x+9*d*u)},{n(hip[1]+50*u)} {n(x+4*d*u)},{n(bot)}', w=2)
    else: out += leg(f1, -7 if d > 0 else 7) + leg(f2, 7 if d > 0 else -7)
    # The body, with the part of a kurta that hangs below the waist.
    A, B, C, D = on(-22, 66), on(22, 66), on(21, 0), on(-21, 0); nl, nr = on(-9, 73), on(9, 73)
    body = top if w != 'sari' else k['over']
    d0 = f'M{n(A[0])},{n(A[1])}Q{n(nl[0]-4)},{n(nl[1]+2)} {n(nl[0])},{n(nl[1])}L{n(nr[0])},{n(nr[1])}Q{n(nr[0]+4)},{n(nr[1]+2)} {n(B[0])},{n(B[1])}L{n(C[0])},{n(C[1])}'
    if hem and pose in ('stand', 'walk', 'run', 'jump'):
        sway = 8 * u if pose == 'walk' else 14 * u if pose == 'run' else 3 * u; b0 = hip[1] + hem * u
        d0 += f'L{n(hip[0]+(23*u+sway if hem > 10 else 22*u))},{n(b0)}Q{n(hip[0])},{n(b0+5*u)} {n(hip[0]-(23*u+sway if hem > 10 else 22*u))},{n(b0)}'
    elif hem > 10 and pose in ('sit', 'squat'):
        kx = hip[0] + (46 if pose == 'sit' else 34) * d * u; ky = hip[1] + (-14 if pose == 'sit' else -22) * u
        pts = [(kx, ky), (kx + 5 * d * u, ky + 26 * u), (hip[0] - 20 * d * u, hip[1] + 14 * u)]
        if d < 0: pts.reverse()
        d0 += ''.join(f'L{n(px)},{n(py)}' for px, py in pts)
    out += path(f'M{n(sh[0]+3*d*u)},{n(sh[1])}L{n(head[0])},{n(head[1])}', w=16 * u) + path(f'M{n(sh[0]+3*d*u)},{n(sh[1])}L{n(head[0])},{n(head[1])}', w=11 * u, ink=skin)
    out += path(d0 + f'L{n(D[0])},{n(D[1])}Z', body)
    if not back and w in ('kurta', 'shirt'): c1, c2 = on(6 * d, 70), on(6 * d, 38 if w == 'kurta' else 4); out += line(c1, c2, w=2)
    if w == 'sari':
        p1, p2, p3, p4 = on(-17 * d, 68), on(-2 * d, 72), on(21 * d, 14), on(14 * d, 0); out += poly(p1, p2, p3, p4, on(-10 * d, 24), fill=top)
    if w == 'kameez':
        p1, p2 = on(-18, 68), on(18, 68); m = on(4 * d, 40); out += path(f'M{n(p1[0])},{n(p1[1])}Q{n(m[0])},{n(m[1])} {n(p2[0])},{n(p2[1])}', w=13 * u) + path(f'M{n(p1[0])},{n(p1[1])}Q{n(m[0])},{n(m[1])} {n(p2[0])},{n(p2[1])}', w=8 * u, ink=k['over'])
    hs = u * k['big']
    out += at(*head, _head(k, mood, back), s=hs, turn=nod * d + lean * .5 * d, flip=d < 0)
    out += arm(s2, b)
    return f'<g transform="rotate({n(turn)} {n(x)} {n(y)})">{out}</g>' if turn else out

# ---- Animals. Each stands on (x, y) and faces right unless turned.
def dog(x, y, d=1, s=1, c='#C99A5B', pose='stand', mouth=''):
    if pose == 'sleep': return at(x, y, path('M-50,0Q-62,-40 -14,-42Q36,-46 48,-14Q52,0 40,0Z', c), path('M-48,-6q-22,-6 -14,-20', w=8), path('M-48,-6q-22,-6 -14,-20', w=4, ink=c), oval(38, -16, 20, 16, c), path('M26,-28q-8,18 4,22q6,-10 6,-20Z', DARKWOOD), path('M40,-18q4,4 8,0', w=2.4), dot(57, -14, 4), s=s, flip=d < 0)
    legs = [(-34, 0), (-22, 0), (22, 0), (34, 0)] if pose == 'stand' else [(-60, -8), (-44, -2), (44, -4), (58, -12)]
    return at(x, y, path('M-40,-46q-24,-10 -20,-32', w=10), path('M-40,-46q-24,-10 -20,-32', w=5, ink=c), *[limb([(fx * .8, -34), (fx, fy - 4)], c, 8) for fx, fy in legs], path('M-44,-54Q0,-64 36,-56Q48,-44 36,-30Q0,-24 -40,-30Q-52,-42 -44,-54Z', c), oval(48, -68, 20, 18, c), path('M56,-74q22,2 20,12q-6,8 -22,4Z', c), dot(75, -66, 4), dot(54, -73, 2.8), path('M36,-84q-12,8 -8,26q10,0 14,-20Z', DARKWOOD), mouth, s=s, flip=d < 0)
def pup(x, y, d=1): return dog(x, y, d, .42, '#DDB57C', 'sleep')
def goat(x, y, d=1, s=1, fat=0, c=WHITE, mouth='', low=False):
    head = path('M-14,-10Q8,-20 18,0Q24,14 14,18Q2,18 -8,8Z', c) + path('M-10,-10q-14,-2 -20,8q12,6 20,0Z', c) + path('M-4,-14q-4,-18 -16,-20M4,-14q0,-18 -10,-24', w=5) + dot(4, -3, 2.8) + path('M10,18q0,10 -3,14', w=4) + path('M12,10l6,-2', w=2)
    return at(x, y, *[limb([(fx, -30), (fx, -4)], c, 7) for fx in (-32, -20, 20, 32)], path(f'M-42,-60Q0,{-70-fat*.4} 40,-62Q{54+fat*.2},-44 40,-28Q0,{-22+fat*.3} -40,-28Q{-54-fat*.2},-44 -42,-60Z', c), path('M-46,-58q-12,-10 -8,-16q10,2 12,12Z', c), limb([(36, -54), (50, -40 if low else -78)], c, 13), at(56, -34 if low else -86, head, turn=40 if low else 0), mouth, s=s, flip=d < 0)
def cow(x, y, d=1, s=1, sit=False, c='#EFE6D6', low=False):
    legs = path('M-60,-2Q-40,-22 0,-10M20,-4q30,-20 56,-2', w=16) + path('M-60,-2Q-40,-22 0,-10M20,-4q30,-20 56,-2', w=10, ink=c) if sit else ''.join(limb([(fx, -50), (fx, -8)], c, 13) + flat(fx - 9, -9, 18, 9, INK, 2) for fx in (-62, -44, 44, 62))
    top = 0 if not sit else 44
    head = path('M-24,-24Q8,-36 24,-14L46,12Q50,30 34,32Q14,30 -12,10Z', c) + path('M-20,-20q-22,-4 -28,10q16,10 28,2Z', c) + path('M-10,-28q-14,-16 2,-34M6,-30q2,-18 18,-22', w=6) + dot(8, -10, 3.6) + path('M34,18l6,-2M30,28q8,0 14,-4', w=2.4)
    return at(x, y, at(0, 0, path('M-78,-96q-20,20 -12,56', w=5), dot(-90, -38, 6, 10)) if not sit else path('M-80,-40q-24,10 -22,30', w=5), legs, at(0, top, path('M-80,-104Q-30,-118 30,-112Q50,-128 70,-104Q86,-76 72,-52Q0,-38 -76,-50Q-92,-80 -80,-104Z', c), plain('M-50,-108q30,-6 34,14q-8,22 -30,16q-20,-10 -4,-30ZM10,-70q22,-8 28,10q-14,16 -34,8Z', '#B98A62'), limb([(66, -92), (92, -106 if not low else -70)], c, 24), at(104, -112 if not low else -62, head, turn=30 if low else 0)), s=s, flip=d < 0)
def crow(x, y, d=1, s=1, fly=False, mouth=''):
    wing = path('M-6,-16Q-20,-54 -46,-58Q-34,-30 10,-12Z', BLACK) + path('M4,-16Q10,-56 38,-66Q34,-32 14,-10Z', BLACK) if fly else path('M-24,-14Q-4,-30 10,-14Q-6,-2 -34,2Z', '#4A4244')
    return at(x, y, '' if fly else line((-2, -4), (-2, 10)) + line((6, -4), (6, 10)), path('M-38,2Q-10,-34 16,-30Q34,-36 34,-20Q26,-2 0,0Q-14,0 -38,2Z', BLACK), path('M32,-26l18,5l-18,5Z', GREY), dot(25, -24, 2.6, fill=WHITE), wing, mouth, s=s, flip=d < 0)
def bird(x, y, d=1, s=1, c='#C98B5B', fly=False):
    wing = path('M-4,-14Q-22,-40 -34,-36Q-30,-14 6,-8Z', '#8A5A3C') + path('M4,-14Q8,-44 26,-46Q26,-20 12,-8Z', '#8A5A3C') if fly else path('M-18,-10Q-2,-24 6,-10Q-6,0 -18,-10Z', '#8A5A3C')
    return at(x, y, '' if fly else line((-2, -2), (-2, 7), w=2) + line((4, -2), (4, 7), w=2), path('M-34,-4Q-10,-26 10,-24Q24,-26 24,-14Q18,2 0,0Q-14,0 -34,-4Z', c), poly((23, -18), (34, -14), (23, -11), fill=GOLD, w=2), dot(16, -17, 2.4), wing, s=s, flip=d < 0)
def monkey(x, y, d=1, s=1, mood='happy', a=(38, -34), b=(30, -10)):
    c, f = '#9B6B43', '#E6BE93'
    return at(x, y, path('M-24,-10Q-62,-8 -56,-52', w=11), path('M-24,-10Q-62,-8 -56,-52', w=6, ink=c), limb([(10, -48), a], c, 9), path('M-26,0Q-34,-58 4,-60Q32,-54 28,0Z', c), oval(4, -18, 14, 17, f, 2.4), limb([(-14, -4), (14, -2)], c, 12), limb([(-6, -46), (6, -22), b], c, 9), oval(-14, -78, 8, 9, f), oval(26, -78, 8, 9, f), oval(6, -80, 22, 21, c), path('M-8,-82q2,-14 14,-8q12,-6 14,8q0,18 -14,18t-14,-18Z', f, 2.4), dot(1, -81, 2.6), dot(12, -81, 2.6), path('M0,-71q6,6 12,0' if mood == 'happy' else 'M1,-68q5,-5 10,0', w=2.4), s=s, flip=d < 0)
def fish(x, y, s=1, d=1, turn=0, c='#7FAFC0'): return at(x, y, path('M-26,0L-46,-14V14Z', c), path('M-30,0Q0,-28 32,0Q0,26 -30,0Z', c), dot(18, -4, 3), path('M8,-10q-6,9 0,18', w=2), s=s, turn=turn, flip=d < 0)

# ---- Out of doors.
def sky(top=SKY, ground=GRASS, y=330): return flat(0, 0, 480, 480, top) + flat(0, y, 480, 480 - y, ground) + line((-5, y), (485, y))
def sun(x=400, y=70, r=34): return ''.join(line((x + math.cos(t) * r * 1.3, y + math.sin(t) * r * 1.3), (x + math.cos(t) * r * 1.65, y + math.sin(t) * r * 1.65), ink=GOLD, w=5) for t in [k * math.pi / 5 for k in range(10)]) + oval(x, y, r, fill=GOLD)
def moon(x=400, y=70): return plain(f'M{x},{y-32}a32,32 0 1,0 26,50a26,26 0 1,1 -26,-50Z', '#F6E7B4') + ''.join(dot(a, b, 2.4, fill='#F6E7B4') for a, b in ((60, 50), (140, 90), (230, 40), (300, 100), (330, 30)))
def cloud(x, y, s=1, c=WHITE): return at(x, y, path('M-50,14Q-72,-6 -44,-18Q-38,-46 -8,-36Q14,-56 34,-32Q66,-32 58,-6Q66,14 40,14Z', c), s=s)
def rain(seed=0, y0=60, y1=470): return ''.join(line((x, y), (x - 8, y + 24), ink='#5E94B0', w=3) for k in range(60) for x, y in [((k * .618034 + seed * .37) % 1 * 480, y0 + (k * .754878 + seed * .21) % 1 * (y1 - y0))])
def tree(x, y, s=1, fruit=None, bare=False): return at(x, y, path('M-16,0Q-8,-60 -16,-120L-4,-104L0,-140L10,-104L22,-124Q8,-60 18,0Z', WOOD), path('M-90,-140Q-116,-190 -66,-206Q-60,-258 0,-246Q54,-268 72,-214Q120,-196 92,-146Q60,-110 10,-126Q-50,-104 -90,-140Z', LEAF), path('M-50,-170q12,12 26,2M10,-200q14,12 28,0M20,-154q14,10 26,0', w=2.4), *[mango(a, b, fruit) for a, b in ((-58, -150), (-20, -190), (34, -176), (62, -150), (2, -146))] if fruit else '', s=s)
def mango(x, y, s=1): return at(x, y, path('M-2,-14Q18,-12 14,6Q6,20 -8,14Q-18,2 -2,-14Z', GOLD, 2.6), path('M-2,-14l3,-8', w=2.6), s=s)
def bush(x, y, s=1): return at(x, y, path('M-44,0Q-60,-28 -30,-34Q-16,-58 8,-42Q40,-48 40,-22Q56,-8 44,0Z', '#6F9A56'), s=s)
def hut(x, y, s=1, wall='#E2B98A', door=TEAL): return at(x, y, box(-80, -110, 160, 110, wall), box(-24, -78, 48, 78, door), path('M-104,-104L-66,-172H66L104,-104Z', CLAY), path('M-82,-120H82M-72,-138H72M-62,-154H62', w=2.4), box(42, -80, 26, 26, SKY), s=s)
def wall(c='#EBCB9C', y=360, floor=SAND): return flat(0, 0, 480, 480, c) + flat(0, y, 480, 480 - y, floor) + line((-5, y), (485, y))
def road(y=360): return flat(0, y, 480, 480 - y, '#A9A39B') + line((-5, y), (485, y)) + ''.join(flat(x, y + 58, 50, 7, CREAM) for x in (10, 130, 250, 370))
def river(y=340, top=SKY): return flat(0, 0, 480, 480, top) + flat(0, y, 480, 480 - y, WATER) + line((-5, y), (485, y)) + path(f'M40,{y+40}q14,-10 28,0t28,0M300,{y+30}q14,-10 28,0t28,0M180,{y+90}q14,-10 28,0t28,0M390,{y+100}q14,-10 28,0t28,0', w=3, ink=WHITE)
def town(y=330, c=('#E8C79A', '#D9A68B', '#CFC6A5')): return ''.join(box(x, y - h, w, h, c[i % 3]) + ''.join(box(x + 14 + j * 34, y - h + 18, 18, 24, SKY, line=2.4) for j in range(int((w - 14) // 34))) for i, (x, w, h) in enumerate(((-10, 110, 150), (100, 90, 110), (190, 120, 170), (310, 80, 120), (390, 110, 160))))

# ---- Indoors, doors and furniture.
def door(x, y, w=110, h=210, c=TEAL, open=False, key=False, inside='#5B4636'):
    if open: return box(x, y - h, w, h, inside) + poly((x, y - h), (x - 38, y - h + 16), (x - 38, y + 12), (x, y), fill=c)
    return box(x - 9, y - h - 9, w + 18, h + 9, WOOD) + box(x, y - h, w, h, c) + box(x + 14, y - h + 18, w - 28, h * .34, 'none', line=2.4) + box(x + 14, y - h * .52, w - 28, h * .42, 'none', line=2.4) + oval(x + w - 14, y - h * .47, 6, fill=GOLD) + (keyring(x + w - 14, y - h * .47 + 6, 1.35) if key else '')
def keyring(x, y, s=1, turn=0): return at(x, y, line((0, 0), (0, 16), w=5), oval(0, 26, 10, fill='none', w=5), line((0, 0), (0, 16), ink=GOLD, w=2), path('M0,36l-8,18h16Z', CLAY, 2.4), s=s, turn=turn)
def window(x, y, w=110, h=90, c=SKY, bars=True): return box(x - 7, y - 7, w + 14, h + 14, WOOD) + box(x, y, w, h, c) + (''.join(line((x + w * k / 4, y), (x + w * k / 4, y + h)) for k in (1, 2, 3)) if bars else '')
def cot(x, y, w=230, s=1): return at(x, y, *[box(a, -46, 12, 46, WOOD) for a in (0, w - 12)], box(-4, -50, w + 8, 14, '#E8D9B8', 5), path('M' + 'M'.join(f'{a},-50l10,14m0,-14l-10,14' for a in range(8, w - 8, 22)), w=1.8), s=s)
def chair(x, y, s=1, d=1): return at(x, y, box(-28, -52, 56, 10, WOOD, 2), box(-28, -122, 9, 122, WOOD, 2), box(18, -46, 8, 46, WOOD, 2), box(-22, -114, 7, 60, SAND), s=s, flip=d < 0)
def table(x, y, w=150, h=80, c=WOOD): return box(x + 10, y - h, 11, h, c) + box(x + w - 21, y - h, 11, h, c) + box(x, y - h - 10, w, 14, c, 3)
def bench(x, y, w=170): return box(x + 12, y - 52, 12, 52, DARKWOOD) + box(x + w - 24, y - 52, 12, 52, DARKWOOD) + box(x, y - 60, w, 13, WOOD, 3)
def bulb(x, on=True): return line((x, 0), (x, 52)) + (dot(x, 78, 90, fill='#FFF3C4" opacity=".55') if on else '') + box(x - 8, 50, 16, 12, GREY) + oval(x, 76, 16, 17, '#FFE48A' if on else '#6F7783')
def mat(x, y, w=260, c=CLAY): return poly((x, y), (x + w, y), (x + w + 26, y + 46), (x - 26, y + 46), fill=c) + poly((x + 8, y + 9), (x + w - 8, y + 9), (x + w + 8, y + 37), (x - 8, y + 37), ink=GOLD, w=3)

# ---- Things.
def cup(x, y, s=1, steam=True): return at(x, y, poly((-11, -24), (11, -24), (8, 0), (-8, 0), fill='#D9925B', w=2.6), line((-11, -20), (11, -20), w=2), path('M-4,-32q-5,-6 0,-12M5,-32q-5,-6 0,-12', w=2.4, ink=GREY) if steam else '', s=s)
def tray(x, y, cups=3, w=96): return ''.join(cup(x - w / 2 + 20 + k * 28, y - 3) for k in range(cups)) + box(x - w / 2, y - 4, w, 9, GREY, 3)
def kettle(x, y, s=1): return at(x, y, path('M-26,0Q-34,-36 0,-38Q34,-36 26,0Z', GREY), path('M26,-14q18,0 22,-20', w=8), path('M26,-14q18,0 22,-20', w=3, ink=GREY), path('M-20,-34q20,-34 40,0', w=4), oval(0, -41, 5, fill=INK), s=s)
def pot(x, y, s=1, c='#B7743F'): return at(x, y, path('M-18,-44H18L14,-36Q38,-24 28,-4Q22,2 0,2T-28,-4Q-38,-24 -14,-36Z', c), s=s)
def bucket(x, y, s=1, c=NAVY, water=True): return at(x, y, path('M-24,-46Q0,-78 24,-46', w=3), poly((-26, -46), (26, -46), (19, 0), (-19, 0), fill=c), oval(0, -46, 26, 7, WATER if water else '#22323F'), s=s)
def stove(x, y, fire=True): return path(f'M{x-50},{y}V{y-50}H{x-24}Q{x},{y-34} {x+24},{y-50}H{x+50}V{y}Z', '#B5714B') + path(f'M{x-22},{y}q0,-28 22,-28t22,28Z', '#4B2F26') + (path(f'M{x-14},{y}q-4,-16 6,-22q0,10 6,4q8,-10 4,-18q18,14 8,36Z', '#F08A3C', 2) if fire else '')
def pan(x, y, s=1, roti=None): return at(x, y, line((36, -2), (78, -8), w=7), oval(0, 0, 40, 9, '#4A4A4C'), oval(0, -4, 28, 7, roti, 2.4) if roti else '', s=s)
def smoke(x, y, s=1): return at(x, y, path('M-10,0Q-40,-20 -14,-40Q-34,-70 4,-76Q36,-84 34,-54Q58,-34 28,-20Q24,2 -10,0Z', '#8E8A88'), s=s)
def roti(x, y, s=1, c='#EBCB8E', odd=False): return at(x, y, path('M-24,-4Q-30,-22 -8,-18Q6,-34 18,-16Q36,-12 24,4Q22,20 4,12Q-16,24 -24,-4Z' if odd else 'M-24,0a24,20 0 1,1 48,0a24,20 0 1,1 -48,0Z', c, 2.6), dot(-6, -2, 4, 3, '#B9803F'), dot(8, 3, 4, 3, '#B9803F'), dot(4, -9, 3, 2, '#B9803F'), s=s)
def basket(x, y, s=1, fruit=5, hole=False): return at(x, y, ''.join(mango(-26 + k * 14, -44 - (k % 2) * 8) for k in range(fruit)), path('M-40,-38H40L28,0H-28Z', '#C99A5B'), path('M-37,-26H37M-33,-13H33M-20,-38l4,38M0,-38v38M20,-38l-4,38', w=2), path('M10,-10l14,-4l-2,14h-14Z', '#4B2F26', 2) if hole else '', s=s)
def slipper(x, y, s=1, d=1, c=CLAY, turn=0): return at(x, y, path('M-26,0Q-28,-9 -14,-9Q4,-7 24,-9Q34,-4 26,2H-20Z', '#5B3A28', 2.6), path('M-2,-8Q8,-24 20,-8', w=6), path('M-2,-8Q8,-24 20,-8', w=2.6, ink=c), s=s, turn=turn, flip=d < 0)
def kite(x, y, s=1, turn=0, a=CLAY, b=GOLD): return at(x, y, poly((0, -40), (32, 0), (0, 40), (-32, 0), fill=a), poly((0, -40), (0, 40), (-32, 0), fill=b), path('M-32,0Q0,-22 32,0', w=2.4), poly((0, 40), (10, 58), (-10, 58), fill=b), s=s, turn=turn)
def umbrella(x, y, s=1, c=CLAY, turn=0): return at(x, y, line((0, 0), (0, -120), w=5), path('M0,0q0,14 -12,10', w=5), path('M-84,-92Q-72,-164 0,-166Q72,-164 84,-92Q70,-104 56,-92Q42,-104 28,-92Q14,-104 0,-92Q-14,-104 -28,-92Q-42,-104 -56,-92Q-70,-104 -84,-92Z', c), path('M-28,-92Q-24,-140 0,-166Q24,-140 28,-92', w=2.4), line((0, -166), (0, -176), w=4), s=s, turn=turn)
def bag(x, y, s=1, c=CLAY): return at(x, y, path('M-16,-52v-12h32v12', w=5), box(-42, -52, 84, 52, c, 7), line((-42, -30), (42, -30), w=2.4), box(-7, -36, 14, 12, GOLD, 2, line=2.4), s=s)
def sack(x, y, s=1, c='#C9A877'): return at(x, y, path('M-22,-46Q-38,-16 -26,0H26Q38,-16 22,-46Z', c), path('M-16,-46q-4,-24 16,-24t16,24', w=4), s=s)
def ball(x, y, r=9, c=CLAY): return oval(x, y, r, fill=c, w=2.6) + path(f'M{n(x-r*.6)},{n(y-r*.6)}q{n(r*.8)},{n(r*.6)} 0,{n(r*1.3)}', w=1.8)
def bat(x, y, turn=0, s=1): return at(x, y, line((0, 0), (0, -26), w=8), line((0, 0), (0, -26), ink=CLAY, w=4), box(-9, 0, 18, 62, '#E3BE86', 4), s=s, turn=turn)
def stumps(x, y): return ''.join(limb([(x + k * 11, y - 2), (x + k * 11, y - 62)], '#E3BE86', 4) for k in (-1, 0, 1))
def letter(x, y, s=1, turn=0, bitten=False): return at(x, y, path('M-26,-17H26V17H8q-2,-8 -10,-4q-2,-10 -10,-4q-8,-6 -14,2Z', WHITE, 2.6) if bitten else box(-26, -17, 52, 34, WHITE, 2, line=2.6) + path('M-26,-17L0,4L26,-17', w=2.4) + flat(12, -13, 10, 8, CLAY), s=s, turn=turn)
def cycle(x, y, s=1, d=1, basket=False, turn=0): return at(x, y, *[oval(a, -34, 32, fill='none', w=6) + path(f'M{a-30},-34h60M{a},-64v60M{a-21},-55l42,42M{a+21},-55l-42,42', w=1.4) for a in (-56, 56)], path('M-56,-34L-26,-84L34,-88M-26,-84L-4,-34L34,-88M-56,-34H-4', w=6), path('M-56,-34L-26,-84L34,-88M-26,-84L-4,-34L34,-88M-56,-34H-4', w=3, ink=CLAY), path('M56,-34L32,-106h18', w=6), path('M-26,-84l-4,-12', w=5), path('M-46,-98q16,-8 32,0l-4,6h-20Z', INK), oval(-4, -34, 8, fill=GREY), path('M50,-76h38l-6,-32h-34Z', '#C99A5B') if basket else '', s=s, turn=turn, flip=d < 0)
def bus(x, y, s=1, d=1, c=CLAY, faces=0): return at(x, y, box(-150, -150, 300, 126, c, 16), flat(-148, -76, 296, 12, CREAM), *[box(-134 + k * 50, -134, 38, 40, SKY, 4) for k in range(4)], box(74, -134, 40, 104, NAVY, 4), box(122, -134, 26, 46, SKY, 4), *[oval(-115 + k * 50, -108, 11, fill=BROWN, w=2.4) + path(f'M{-126+k*50},-110q11,-18 22,0Z', BLACK, 2) for k in range(faces)], *[oval(a, -24, 24, fill='#3B3533') + oval(a, -24, 10, fill=GREY) for a in (-90, 96)], oval(148, -50, 7, fill=GOLD), s=s, flip=d < 0)
def car(x, y, s=1, d=1, c=GOLD): return at(x, y, path('M-90,-24V-52Q-86,-60 -62,-62L-40,-96H36L62,-62Q92,-58 92,-40V-24Z', c), path('M-48,-62L-32,-88H-4V-62ZM6,-88H30L48,-62H6Z', SKY), *[oval(a, -20, 20, fill='#3B3533') + oval(a, -20, 8, fill=GREY) for a in (-52, 54)], s=s, flip=d < 0)
def tuft(x, y, s=1): return at(x, y, path('M-22,0Q-30,-26 -34,-40Q-14,-30 -8,-6Q-10,-34 -4,-54Q8,-32 6,-6Q14,-34 32,-42Q28,-18 20,0Z', LEAF), s=s)
def balloon(x, y, c=CLAY, to=None): return (line((x, y + 26), to, w=2) if to else '') + oval(x, y, 20, 25, c) + path(f'M{x-8},{y-12}q4,-6 10,-6', w=2.4, ink=WHITE)
def drum(x, y, s=1, turn=0): return at(x, y, path('M-44,-24Q0,-40 44,-24V24Q0,40 -44,24Z', CLAY), oval(-44, 0, 11, 24, CREAM), oval(44, 0, 11, 24, CREAM), path('M-34,-24L-14,30L6,-32L26,30L38,-24', w=2.4, ink=GOLD), s=s, turn=turn)
def notes(x, y, s=1, c=INK): return at(x, y, path('M0,0V-34L24,-40V-6', w=4, ink=c), dot(-6, 0, 8, 6, c), dot(18, -6, 8, 6, c), s=s)
def banana(x, y, s=1, turn=0): return at(x, y, path('M-6,24Q-30,-4 -8,-34L-2,-32Q-8,-4 14,16Q6,28 -6,24Z', GOLD, 2.6), line((-5, -33), (-3, -40), w=5), s=s, turn=turn)
def lamp(x, y, s=1, lit=True): return at(x, y, (dot(0, -30, 60, fill='#FFE9A8" opacity=".45') if lit else ''), path('M0,-14q-12,-16 0,-32q12,16 0,32Z', '#F6A63C', 2.4) if lit else '', path('M-28,-14H30Q22,6 0,6T-28,-14Z', '#B7743F'), s=s)
def spark(x, y, r=30, c=GOLD): return ''.join(line((x + math.cos(t) * r * .5, y + math.sin(t) * r * .5), (x + math.cos(t) * r, y + math.sin(t) * r), ink=c, w=4) for t in [k * math.pi / 4 for k in range(8)])
def rays(x, y, r=20, lo=200, hi=340, k=4): return ''.join(line((x + math.cos(t) * r, y + math.sin(t) * r), (x + math.cos(t) * r * 1.6, y + math.sin(t) * r * 1.6), w=3) for t in [math.radians(lo + (hi - lo) * i / (k - 1)) for i in range(k)])
def heart(x, y, s=1): return at(x, y, path('M0,12C-26,-6 -14,-26 0,-12C14,-26 26,-6 0,12Z', CLAY, 2.6), s=s)
def nest(x, y, s=1, eggs=0, chicks=0): return at(x, y, ''.join(oval(-14 + k * 14, -18, 8, 11, WHITE, 2.4) for k in range(eggs)), ''.join(at(-18 + k * 18, -22, oval(0, 0, 9, 9, GOLD, 2.4), poly((-4, -7), (0, -18), (4, -7), fill=CLAY, w=2), dot(-3, 0, 1.6), dot(3, 0, 1.6)) for k in range(chicks)), path('M-36,-14Q0,-2 36,-14Q30,12 0,12T-36,-14Z', '#A67C48'), path('M-30,-8L-6,6M-10,-6L18,6M14,-6L30,-2M-24,4L4,-4', w=2), s=s)
