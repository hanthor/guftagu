"""Everyday situations in four pictures each, for strips.txt: our own, set in places a South Asian speaker knows.

What each picture has to show is what strips.txt tells beside it. The first twelve situations there were drawn otherwise and aren't here.
"""
from stories import *

SITUATIONS = {}
def p(*a, **k): return person(*a, apart=True, **k)
def strip(name, *pictures): assert len(pictures) == 4, name; SITUATIONS[name] = [''.join(q) for q in pictures]

MARD = look(TAN, BLACK, 'short', 'kurta', GOLD, CREAM, extra='tash', **A)
SAHAB = look(TAN, SILVER, 'bald', 'shirt', WHITE, NAVY, extra='glasses', **A)
DUKAN = look(BROWN, BLACK, 'short', 'kurta', MINT, CREAM, extra='tash', **A)
KULI = look(DEEP, BLACK, 'turban', 'kurta', CLAY, CREAM, over=GOLD, extra='tash', **A)
NURSE = look(TAN, BLACK, 'bun', 'kameez', WHITE, WHITE, over=MINT, extra='glasses', **A)
SANA = look(BROWN, BLACK, 'pony', 'kameez', ROSE, NAVY, over=PLUM, **A)
MEENA = look(TAN, BLACK, 'bun', 'kameez', GOLD, TEAL, over=CLAY, **A)
KHALA = look(BROWN, BLACK, 'braid', 'sari', NAVY, over=ROSE, extra='bindi', **A)
DULHAN = look(TAN, BLACK, 'veil', 'sari', CLAY, over='#D9463D', extra='bindi', **A)
DULHA = look(BROWN, BLACK, 'turban', 'kurta', CREAM, WHITE, over=GOLD, extra='tash', **A)
STUDENT = look(BROWN, BLACK, 'plaits', 'kameez', SKY, WHITE, over=WHITE, s=1.0, big=1.1)

# ---- Things these situations need that the stories don't.
def fingers(x, y, k, skin=BROWN, w=9): return ''.join(limb([(x, y), (x + (i - (k - 1) / 2) * w, y - 19)], skin, 5) for i in range(k))
def phone(x, y, s=1, turn=0, broken=False, face=SKY): return at(x, y, box(-9, -16, 18, 32, INK, 4, line=2), flat(-6, -12, 12, 22, face), path('M-6,-6L2,0L-3,4L6,10M2,0L6,-8', w=1.8) if broken else '', s=s, turn=turn)
def clock(x, y, hour, r=34, minute=0):
    m, h = math.radians(minute * 6 - 90), math.radians((hour + minute / 60) * 30 - 90)
    return oval(x, y, r, fill=WHITE, w=4) + ''.join(dot(x + math.cos(t) * r * .8, y + math.sin(t) * r * .8, 2) for t in [k * math.pi / 6 for k in range(12)]) + line((x, y), (x + math.cos(h) * r * .48, y + math.sin(h) * r * .48), w=5) + line((x, y), (x + math.cos(m) * r * .72, y + math.sin(m) * r * .72), w=3)
def note(x, y, s=1, c='#9CC59A', turn=0): return at(x, y, box(-22, -12, 44, 24, c, 2, line=2.4), oval(0, 0, 7, w=2), s=s, turn=turn)
def coins(x, y, k=3): return ''.join(oval(x + i * 11, y - i % 2 * 5, 6.5, fill=GOLD, w=2.2) for i in range(k))
def ticket(x, y, turn=0): return at(x, y, box(-16, -10, 32, 20, GOLD, 2, line=2.4), line((-9, -3), (8, -3), w=2), line((-9, 3), (3, 3), w=2), turn=turn)
def paper(x, y, s=1, turn=0): return at(x, y, box(-13, -17, 26, 34, WHITE, 1, line=2.4), line((-7, -9), (7, -9), w=1.8), line((-7, -2), (7, -2), w=1.8), line((-7, 5), (3, 5), w=1.8), s=s, turn=turn)
def book(x, y, c=CLAY, s=1, turn=0): return at(x, y, box(-15, -19, 30, 38, c, 2, line=2.6), line((-9, -19), (-9, 19), w=2), box(-3, -11, 12, 8, CREAM, line=1.8), s=s, turn=turn)
def pen(x, y, turn=30, c=NAVY): return at(x, y, box(-3, -20, 6, 28, c, 2, line=2), poly((-3, 8), (3, 8), (0, 16), fill=GOLD, w=1.8), turn=turn)
def carton(x, y, s=1, c='#CFA06B'): return at(x, y, box(-36, -52, 72, 52, c, 2), flat(-7, -51, 14, 50, '#E7CDA0'), box(-29, -24, 18, 14, WHITE, 1, line=2), s=s)
def gift(x, y, s=1, c=PLUM): return at(x, y, box(-26, -36, 52, 36, c, 2), flat(-5, -35, 10, 34, GOLD), path('M0,-36q-22,-18 -4,-20q8,2 4,20q-4,-18 4,-20q18,2 -4,20', GOLD, 2.4), s=s)
def cylinder(x, y, s=1, turn=0): return at(x, y, path('M-30,-8V-78Q-28,-94 0,-94T30,-78V-8Q28,0 0,0T-30,-8Z', '#D9463D'), box(-14, -112, 28, 18, 'none', 4, line=5), box(-5, -104, 10, 12, GREY, line=2.4), path('M-30,-66H30', w=2), s=s, turn=turn)
def cake(x, y, lit=True): return box(x - 40, y - 34, 80, 34, ROSE, 5) + path(f'M{x-40},{y-22}q10,12 20,0t20,0t20,0t20,0', WHITE, 2.4) + ''.join(box(x + k - 2, y - 52, 5, 18, CREAM, line=2) + (path(f'M{x+k},{y-54}q-6,-8 0,-15q6,7 0,15Z', '#F6A63C', 1.8) if lit else path(f'M{x+k},{y-56}q-5,-6 0,-12t0,-12', w=2, ink=GREY)) for k in (-24, 0, 24))
def plate(x, y, food='', rx=34): return oval(x, y, rx, 9, SILVER, 2.6) + food
def curry(x, y, c='#C2602E'): return plate(x, y, path(f'M{x-20},{y-1}Q{x-18},{y-14} {x},{y-13}T{x+20},{y-1}Z', c, 2.4))
def rotis(x, y, k): return plate(x, y) + ''.join(oval(x, y - 4 - i * 6, 24, 6, '#EBCB8E', 2.2) for i in range(k))
def sweets(x, y, k=5): return plate(x, y, ''.join(oval(x - 18 + i * 18, y - 7, 8.5, fill='#F0A93C', w=2.2) for i in range(3)) + ''.join(oval(x - 9 + i * 18, y - 18, 8.5, fill='#F0A93C', w=2.2) for i in range(k - 3)))
def bowl(x, y, c=CREAM, inside=WHITE): return path(f'M{x-18},{y-14}H{x+18}Q{x+14},{y+2} {x},{y+2}T{x-18},{y-14}Z', c, 2.6) + oval(x, y - 14, 18, 5, inside, 2.4)
def glass(x, y, c=SKY): return poly((x - 9, y - 26), (x + 9, y - 26), (x + 7, y), (x - 7, y), fill=c, w=2.6)
def bananas(x, y, s=1): return at(x, y, ''.join(banana(-12 + k * 11, 0, .9, -16 + k * 14) for k in range(3)), s=s)
def mirror(x, y, w=110, h=200): return box(x, y - h, w, h, '#DCEBEF', 10, line=7) + line((x + 18, y - h + 60), (x + 50, y - h + 24), ink=WHITE, w=5) + line((x + 18, y - h + 90), (x + 72, y - h + 32), ink=WHITE, w=4)
def fan(x, y=60, on=False): return line((x, 0), (x, y), w=5) + (oval(x, y + 4, 96, 13, '#D8CBB4" opacity=".75', 2) + rays(x - 60, y + 26, 16, 60, 120, 3) + rays(x + 60, y + 26, 16, 60, 120, 3) if on else ''.join(poly((x + d * 12, y), (x + d * 96, y - 8), (x + d * 96, y + 12), (x + d * 12, y + 8), fill=WOOD) for d in (-1, 1))) + oval(x, y + 4, 15, 10, GREY)
def counter(x, y, w, h=100, c=WOOD): return box(x, y - h, w, h, c) + box(x - 6, y - h - 10, w + 12, 13, SAND, 3) + ''.join(line((x + k, y - h + 6), (x + k, y - 4), w=2) for k in range(36, w - 10, 36))
def shelf(x, y, w=170, c=(CLAY, GOLD, TEAL, PLUM)): return ''.join(box(x, y + r * 62, w, 9, WOOD, line=2.4) + ''.join(box(x + 8 + k * 32, y + r * 62 - 32 - k % 2 * 8, 24, 32 + k % 2 * 8, c[(k + r) % 4], 3, line=2.4) for k in range(int((w - 10) // 32))) for r in range(2))
def awning(x, y, w, a=CLAY, b=CREAM): return ''.join(path(f'M{x+k*30},{y}h30v34q-15,16 -30,0Z', a if k % 2 == 0 else b, 2.6) for k in range(w // 30))
def shop(x, y, w=210, front=''): return box(x, y - 290, 10, 290, WOOD) + box(x + w - 10, y - 290, 10, 290, WOOD) + awning(x - 15, y - 300, w + 30) + front
def bed(x, y, w=250, head=1):
    return (box(x - 8, y - 104, 14, 104, WOOD, 3) if head > 0 else box(x + w - 6, y - 104, 14, 104, WOOD, 3)) + box(x, y - 52, w, 34, WHITE, 6) + box(x, y - 22, w, 10, WOOD) + (box(x + 4, y - 74, 62, 26, CREAM, 10) if head > 0 else box(x + w - 66, y - 74, 62, 26, CREAM, 10)) + box(x + (w - 12 if head > 0 else 0), y - 60, 12, 60, WOOD, 2)
def abed(k, x, y, w=250, mood='sleep', c=TEAL, arms='', hidden=False):
    """Lying in a bed whose left end is at (x, y), under a cover."""
    face = '' if hidden else at(x + 44, y - 78, _head_up(k, mood), s=k['s'] * k['big'] * .95, turn=-68)
    return bed(x, y, w) + face + path(f'M{x+(22 if hidden else 74)},{y-46}Q{x+(26 if hidden else 80)},{y-(112 if hidden else 92)} {x+130},{y-84}T{x+w-16},{y-66}V{y-22}H{x+(22 if hidden else 74)}Z', c) + path(f'M{x+110},{y-66}q40,10 90,-2', w=2) + arms
def _head_up(k, mood):
    import kit
    return kit._head(k, mood, False)
def satchel(x, y, s=1, c=CLAY, open=False): return at(x, y, path('M-10,-46q10,-18 20,0', w=4), box(-28, -46, 56, 46, c, 9), (path('M-28,-40Q0,-66 28,-40Z', '#5B3A28') if open else path('M-28,-38Q-28,-46 -18,-46H18Q28,-46 28,-38V-26Q0,-12 -28,-26Z', c)), box(-6, -24, 12, 9, GOLD, 2, line=2), s=s)
def purse(x, y, s=1, turn=0, full=False): return at(x, y, note(4, -22, .7, turn=-8) if full else '', box(-20, -24, 40, 26, PLUM, 5, line=2.6), path('M-20,-14H20', w=2.2), oval(0, -13, 4, fill=GOLD, w=2), s=s, turn=turn)
def speaker(x, y, s=1): return at(x, y, box(-28, -86, 56, 86, '#4A4552', 5), oval(0, -28, 19, fill='#77717F'), oval(0, -28, 7, fill=INK), oval(0, -66, 10, fill='#77717F'), s=s)
def coach(x=0, y=430, c=NAVY, wins=(60, 190, 320)): return box(-20, y - 260, 520, 226, c) + flat(-20, y - 96, 520, 16, GOLD) + ''.join(box(k, y - 218, 100, 90, SKY, 5) for k in wins) + ''.join(oval(k, y - 20, 24, fill='#3B3533') + oval(k, y - 20, 9, fill=GREY) for k in (70, 140, 340, 410)) + line((-5, y + 5), (485, y + 5), w=6)
def inside_bus(): return wall('#E9DDC2', 400, '#A9A39B') + ''.join(box(x, 90, 118, 110, SKY, 10) for x in (20, 160, 300)) + line((0, 52), (480, 52), ink=GREY, w=8) + ''.join(line((x, 54), (x, 78), w=3) + oval(x, 90, 11, w=4) for x in (150, 290, 440))
def busseat(x, y, c=TEAL): return box(x - 44, y - 150, 22, 108, c, 8) + box(x - 44, y - 64, 84, 22, c, 8) + box(x - 30, y - 42, 9, 42, GREY) + box(x + 18, y - 42, 9, 42, GREY)
def washing(y, xs, sag=16, ends=(0, 480)): return path(f'M{ends[0]},{y}Q240,{y+sag*2} {ends[1]},{y}', w=2.6) + ''.join(path(f'M{x-28},{y+8}h56v74h-56Z' if k % 2 else f'M{x-22},{y+10}l-18,18l14,12l6,-6v52h40v-52l6,6l14,-12l-18,-18Z', c, 2.8) for k, (x, c) in enumerate(xs))
def toycar(x, y, s=1, broken=False, d=1): return at(x, y, path('M-34,-10V-24H-16L-6,-38H14L22,-24H34V-10Z', CLAY, 2.8), oval(-18, -8, 8, fill=INK), '' if broken else oval(20, -8, 8, fill=INK), s=s, flip=d < 0)
def taj(x, y, s=1): return at(x, y, box(-120, -20, 240, 20, WHITE), box(-62, -86, 124, 66, WHITE), path('M-34,-86Q-50,-128 0,-152Q50,-128 34,-86Z', WHITE), line((0, -152), (0, -170), w=4), path('M-18,-20V-54Q0,-80 18,-54V-20Z', '#CBD5DA'), *[path(f'M{k-7},-20V-52Q{k},-66 {k+7},-52V-20Z', '#CBD5DA', 2.2) for k in (-42, 42)], *[box(k - 6, -128, 12, 108, WHITE) + path(f'M{k-9},-128Q{k},-150 {k+9},-128Z', WHITE) for k in (-104, 104)], *[path(f'M{k-13},-86Q{k},-112 {k+13},-86Z', WHITE) for k in (-48, 48)], s=s)
def blackboard(x, y, w=190, h=110): return box(x, y, w, h, '#3E5A4E', 3, line=7) + path(f'M{x+24},{y+40}q14,-16 28,0t28,0M{x+24},{y+72}h70', w=3, ink=CREAM)
def desk(x, y, w=130): return table(x, y, w, 62, '#C08B52')
def shawl(x, y, c=ROSE, s=1): return at(x, y, path('M-34,0H34V78H-34Z', c), path('M-34,16H34M-34,62H34', w=3, ink=GOLD), path('M-30,78v10M-18,78v10M-6,78v10M6,78v10M18,78v10M30,78v10', w=2.2), s=s)
def ladder(x, y, h=230): return line((x - 20, y), (x - 8, y - h), w=7) + line((x + 24, y), (x + 34, y - h), w=7) + ''.join(line((x - 18 + k * .06 * 12, y - k * 34 - 22), (x + 25 + k * .5, y - k * 34 - 22), w=5) for k in range(int(h // 34)))
def switch(x, y): return box(x, y, 34, 46, CREAM, 5) + box(x + 10, y + 11, 14, 24, WHITE, 3, line=2.4)
def shoe(x, y, d=1, c=INK): return at(x, y, path('M-20,0V-18H-4Q0,-8 22,-6V0Z', c, 2.6), flip=d < 0)
def chunni(k, c): return dict(k, top=c)
def puddle(x, y, w=90): return f'<ellipse cx="{x}" cy="{y}" rx="{w}" ry="13" fill="{WATER}" opacity=".85"/>'
def tears(x, y): return path(f'M{x},{y}q-6,10 0,13q6,-3 0,-13Z', '#6FB3D6', 1.6)
def ring(x, y, d=1): return rays(x, y, 20, -50 if d > 0 else 130, 50 if d > 0 else 230, 4)
NIGHTWALL = '#5A6480'

strip('late',
    [wall(), window(300, 70), abed(YOUTH, 40, 430, 270, 'oh'), table(330, 430, 90, 70), clock(375, 312, 9, 36), rays(375, 312, 46, 200, 340, 5)],
    [sky(), town(), road(), bus(390, 440, .95, 1, CLAY, 3), p(YOUTH, 110, 450, 'run', mood='shout', a=(190, 270), b=(50, 300))],
    [wall('#D9D5B8'), clock(240, 90, 9, 44, 45), p(YOUTH, 110, 440, mood='sad', a=(168, 330), b=(162, 338)), p(SAHAB, 350, 440, d=-1, mood='angry', a=(284, 180), b=(390, 330))],
    [wall('#D9D5B8'), window(320, 70), clock(120, 90, 10, 36), chair(150, 440), p(YOUTH, 150, 440, 'sit', b=(236, 320), a=(224, 322)), table(196, 440, 180, 94), paper(250, 330, 1, 60), pen(238, 314, 20), box(306, 268, 58, 44, NAVY, 4), box(328, 312, 14, 22, GREY)])

strip('bus_seat',
    [inside_bus(), busseat(180, 430), p(YOUTH, 180, 430, 'sit', b=(232, 340)), busseat(370, 430, CLAY), p(MARD, 370, 430, 'sit', b=(420, 340), mood='calm')],
    [inside_bus(), busseat(180, 430), p(YOUTH, 180, 430, 'sit', b=(232, 340), mood='oh'), p(DADI, 340, 440, d=-1, mood='worry', a=(290, 106)), sack(395, 440, .8, CLAY)],
    [inside_bus(), busseat(150, 430), p(YOUTH, 270, 440, d=-1, mood='grin', a=(196, 330), b=(290, 100)), p(DADI, 390, 440, d=-1, mood='oh')],
    [inside_bus(), busseat(150, 430), p(DADI, 150, 430, 'sit', mood='grin', a=(226, 250), b=(200, 350)), p(YOUTH, 320, 440, d=-1, mood='grin', a=(290, 106))])

strip('wrong_number',
    [wall(), window(320, 70), table(290, 430, 120, 90), pot(350, 332, .8), p(AMMI, 170, 440, a=(236, 300), b=(200, 252)), phone(202, 236, 1.1, 14), ring(226, 226)],
    [sky(), town(), box(300, 340, 150, 100, CLAY), ''.join(mango(326 + k * 32, 330) for k in range(4)), p(MARD, 160, 440, mood='happy', b=(192, 252), a=(240, 300)), phone(194, 236, 1.1, 14), ring(218, 226)],
    [wall(), window(320, 70), table(290, 430, 120, 90), pot(350, 332, .8), p(AMMI, 170, 440, mood='worry', a=(250, 240), b=(200, 252)), phone(202, 236, 1.1, 14), rays(258, 230, 14, 280, 440, 4)],
    [sky(), town(), box(300, 340, 150, 100, CLAY), ''.join(mango(326 + k * 32, 330) for k in range(4)), p(MARD, 160, 440, mood='oh', a=(238, 276), b=(120, 214)), phone(244, 262, 1.3, 14)])

strip('lost_key',
    [HOUSE(False), p(KHALA, 160, 440, mood='worry', a=(222, 330), b=(214, 322)), satchel(218, 380, 1.1, TEAL, True)],
    [wall('#D9A68B', 390, SAND), box(250, 110, 190, 160, WOOD), box(260, 120, 170, 140, '#F3DDB0'), box(290, 226, 116, 12, WOOD), box(306, 238, 9, 22, WOOD), box(382, 238, 9, 22, WOOD), keyring(338, 206, .9, 80), spark(326, 212, 36), p(KHALA, 160, 440, mood='oh', a=(240, 250), b=(230, 290))],
    [wall('#D9A68B', 390, SAND), door(320, 390, 120, 280), box(40, 400, 210, 24, STONE), p(KHALA, 130, 440, 'sit', seat=44, mood='sad', b=(162, 288), a=(190, 360)), phone(166, 272, 1.1, 14), satchel(66, 400, .9, TEAL)],
    [HOUSE(False), p(KHALA, 110, 440, mood='grin', a=(180, 300)), p(ABBU, 250, 440, d=-1, mood='grin', a=(190, 260)), keyring(188, 262, 1.3)])

STATION = lambda: wall('#E5D3AE', 380, '#C9BFAF') + clock(420, 70, 10, 30)
def window_clerk(x, mood='happy', a=None): return box(x, 130, 130, 180, WOOD) + box(x + 10, 140, 110, 130, '#F7EAD0') + at(0, 0, p(dict(SAHAB, s=1.0), x + 66, 372, d=-1, mood=mood, a=a, b=(x + 100, 262))) + box(x - 6, 266, 142, 116, '#C08B52') + box(x - 14, 256, 158, 14, SAND, 3)
strip('ticket',
    [STATION(), window_clerk(340), p(KHALA, 290, 440), p(DADA, 200, 440), p(MARD, 90, 440, mood='calm')],
    [STATION(), window_clerk(320), p(MARD, 190, 440, mood='happy', a=(262, 216), b=(220, 330)), fingers(262, 210, 2, TAN)],
    [STATION(), window_clerk(320, a=(312, 246)), p(MARD, 190, 440, a=(262, 262), b=(250, 290)), note(280, 254, 1), note(272, 264, 1, turn=12)],
    [STATION(), p(MARD, 150, 440, mood='grin', a=(222, 260)), ticket(230, 246, -14), ticket(244, 258, 10), p(AMMI, 340, 440, d=-1, mood='grin', a=(280, 300)), bag(420, 440, .8)])

strip('platform',
    [STATION(), box(20, 60, 200, 60, TEAL, 6), path('M50,90h80M140,90h40', w=5, ink=CREAM), p(DIDI, 240, 440, 'walk', mood='worry', b=(180, 330), a=(290, 330)), bag(170, 440, .95), rays(248, 214, 46, 210, 330, 5)],
    [STATION(), p(DIDI, 150, 440, mood='worry', a=(214, 300)), bag(60, 440, .9), p(KULI, 320, 440, d=-1, mood='happy'), bag(316, 198, .8, TEAL)],
    [STATION(), p(DIDI, 120, 440, mood='oh'), bag(50, 440, .8), p(KULI, 290, 440, d=-1, mood='shout', a=(226, 230), b=(366, 270)), fingers(226, 224, 3, DEEP), bag(286, 198, .8, TEAL)],
    [flat(0, 0, 480, 480, '#E5D3AE'), coach(), p(dict(DIDI, s=.95), 230, 372, mood='grin', a=(296, 200), b=(200, 330)), box(180, 300, 120, 96, NAVY, ink=NAVY), flat(178, 334, 124, 16, GOLD), line((190, 302), (290, 302), w=4), rays(300, 194, 16, 260, 400, 4), p(KULI, 420, 470, d=-1, mood='grin', a=(370, 270))])

TAILOR = lambda: wall('#E3D0B2') + ''.join(shawl(60 + k * 62, 60, c, .7) for k, c in enumerate((TEAL, GOLD, PLUM))) + line((20, 60), (230, 60), w=5)
def machine(x, y): return table(x, y, 130, 84) + path(f'M{x+30},{y-94}v-46h64q12,2 12,16v10h-14v-12h-40v32Z', INK) + oval(x + 32, y - 124, 13, fill=GREY)
def tape(*pts): return line(*pts, w=8) + line(*pts, ink=GOLD, w=4)
strip('tailor',
    [TAILOR(), machine(330, 440), p(MAN, 150, 440, mood='happy', b=(80, 300)), p(DADA, 270, 440, d=-1, mood='calm', a=(182, 262), b=(200, 330)), tape((180, 264), (196, 330), (200, 372))],
    [TAILOR(), mirror(330, 430, 110, 250), p(dict(MAN, wear='shirt', top=CLAY, extra='tash'), 200, 440, mood='shout', a=(270, 280), b=(130, 290)), path('M178,330q22,8 44,0', w=3), path('M230,262l16,-6M170,262l-14,-8', w=3)],
    [TAILOR(), chair(200, 440), p(DADA, 200, 440, 'sit', mood='worry', a=(290, 330), b=(284, 336)), machine(260, 440), path('M270,342q40,-14 84,2l6,22h-94Z', CLAY), p(MAN, 90, 440, mood='calm')],
    [TAILOR(), mirror(340, 430, 110, 250), p(dict(MAN, wear='kurta', top=CLAY, legs=CREAM), 230, 440, mood='grin', a=(290, 290), b=(170, 300)), p(DADA, 90, 440, mood='grin', b=(150, 290))])

CLINIC = lambda: wall('#DCE8E2') + box(50, 60, 90, 90, WHITE, 6) + flat(86, 74, 18, 62, TEAL) + flat(64, 96, 62, 18, TEAL)
strip('doctor',
    [wall('#E6C6A8'), window(330, 60), abed(BOY, 40, 440, 290, 'sad', GOLD), p(AMMI, 250, 450, d=-1, mood='worry', a=(164, 330), lean=18), path('M66,316q-10,-12 0,-22t0,-22', w=3, ink=CLAY)],
    [CLINIC(), bench(190, 440, 130), p(BOY, 260, 440, 'sit', seat=66, mood='worry', d=-1), p(NURSE, 130, 440, mood='happy', a=(222, 330), b=(170, 340)), path('M140,262q10,60 60,64l26,4', w=4), oval(230, 330, 8, fill=GREY), p(AMMI, 390, 440, d=-1, mood='worry', a=(320, 330))],
    [CLINIC(), p(NURSE, 140, 440, mood='happy', a=(216, 290)), at(226, 300, box(-12, -34, 24, 40, '#9C5B34', 4), box(-7, -44, 14, 10, WHITE, line=2.4), box(-12, -20, 24, 14, CREAM, line=2)), p(AMMI, 330, 440, d=-1, mood='happy', a=(252, 296)), p(BOY, 430, 440, d=-1, mood='calm')],
    [sky(), sun(80, 70), tree(410, 340), p(BOY, 180, 440, 'run', mood='grin', a=(240, 300), b=(110, 300)), ball(300, 400, 16), p(AMMI, 400, 440, d=-1, mood='grin', a=(340, 270))])

BARBER = lambda: wall('#CFE0DC') + mirror(320, 300, 130, 210) + table(300, 440, 170, 96)
SHAGGY = path('M-32,14C-52,-46 34,-62 34,-6C22,-18 6,-18 -6,-16C-10,0 -14,14 -16,30Q-28,30 -32,14Z', BLACK)
CAPE = lambda x, y: path(f'M{x-34},{y-146}Q{x+4},{y-160} {x+34},{y-146}Q{x+80},{y-70} {x+66},{y-34}H{x-58}Q{x-60},{y-90} {x-34},{y-146}Z', WHITE)
def in_chair(k, x, y, mood, wild=True): return box(x - 50, y - 160, 24, 110, CLAY, 8) + box(x - 50, y - 62, 104, 24, CLAY, 8) + box(x - 12, y - 40, 20, 40, GREY) + p(k, x, y, 'sit', mood=mood) + CAPE(x, y) + (at(x + 7, y - 174, SHAGGY, s=1.15) if wild else '')
strip('barber',
    [BARBER(), in_chair(YOUTH, 190, 440, 'happy'), p(DUKAN, 80, 440, a=(130, 300)), limb([(206, 330), (240, 300), (246, 262)], BROWN, 11), fingers(246, 256, 2)],
    [BARBER(), in_chair(YOUTH, 190, 440, 'worry'), p(DUKAN, 80, 440, mood='shout', a=(152, 250), b=(130, 200)), line((150, 250), (176, 236), w=5, ink=GREY), line((150, 244), (176, 252), w=5, ink=GREY), ''.join(path(f'M{x},{y}q8,-8 14,2', w=5) for x, y in ((120, 320), (250, 260), (262, 330), (120, 400), (270, 410), (230, 454), (150, 456)))],
    [BARBER(), in_chair(dict(YOUTH, hair=BROWN, style='none'), 190, 440, 'shout', False), at(197, 266, oval(0, 0, 31, 33, BROWN), _head_up(dict(YOUTH, style='bare', hair=BROWN), 'shout'), path('M-26,-18Q-10,-32 8,-30', w=3, ink=WHITE), s=1.0), p(DUKAN, 80, 440, mood='grin', a=(130, 220)), rays(197, 262, 46, 200, 330, 5), ''.join(path(f'M{x},{y}q8,-8 14,2', w=5) for x, y in ((120, 450), (250, 456), (270, 440), (230, 454), (150, 456), (290, 460)))],
    [wall(), window(60, 70), p(dict(YOUTH, style='cap', hair=BROWN, over=GOLD), 170, 440, mood='sad', a=(210, 214), b=(140, 210)), p(LADKI, 340, 440, d=-1, mood='grin', a=(280, 300), b=(370, 280)), rays(330, 260, 40, 220, 320, 4)])

KITCHEN = lambda: wall('#E9D2A6') + shelf(30, 110, 160) + window(330, 70)
def cooker(x, y, fire=True, food='#C2602E'): return box(x - 80, y - 100, 160, 100, '#B7ADA0') + box(x - 86, y - 110, 172, 13, SILVER, 3) + (''.join(path(f'M{x+k},{y-110}q-5,-10 0,-16q5,6 0,16Z', '#4F8FD0', 1.6) for k in (-22, -8, 8, 22)) if fire else '') + line((x - 34, y - 112), (x - 34, y - 124), w=4) + line((x + 34, y - 112), (x + 34, y - 124), w=4) + path(f'M{x-40},{y-160}H{x+40}V{y-134}Q{x+38},{y-124} {x+28},{y-124}H{x-28}Q{x-38},{y-124} {x-40},{y-134}Z', '#5A5B60') + oval(x, y - 160, 40, 7, food) + (path(f'M{x-12},{y-172}q-9,-10 0,-20t0,-20M{x+12},{y-172}q-9,-10 0,-20t0,-20', w=3, ink=GREY) if fire else '')
strip('cylinder',
    [KITCHEN(), cooker(300, 440, False), cylinder(420, 440, .8), p(WOMAN, 150, 440, mood='oh', a=(214, 280), b=(100, 290)), rays(300, 262, 30, 220, 320, 4)],
    [KITCHEN(), cooker(330, 440, False), p(WOMAN, 170, 440, mood='worry', b=(200, 252), a=(236, 320)), phone(202, 236, 1.1, 14), ring(226, 226)],
    [wall(), door(330, 380, 130, 300, open=True, inside=SKY), p(MAN, 360, 440, d=-1, mood='happy', b=(418, 214), a=(310, 330)), cylinder(420, 256, .7), oval(418, 244, 9, 8, TAN, 2.6), p(WOMAN, 140, 440, mood='grin', a=(210, 300))],
    [KITCHEN(), cooker(380, 440), cylinder(270, 440, .75), p(WOMAN, 80, 440, mood='grin', a=(142, 304)), glass(148, 314), p(MAN, 220, 440, d=-1, mood='grin', a=(172, 310))])

ROOF = lambda: flat(0, 0, 480, 480, SKY) + flat(0, 400, 480, 80, SAND) + line((-5, 400), (485, 400)) + box(-10, 214, 220, 190, '#D9A68B') + box(-14, 200, 232, 18, CREAM) + window(60, 270, 80, 70)
def flowerpot(x, y, c=ROSE, s=1): return at(x, y, ''.join(line((0, -24), (k, -52), ink='#4F7A3C', w=4) for k in (-14, 0, 14)) + ''.join(oval(k, -56 - (k == 0) * 6, 9, fill=c, w=2.2) + dot(k, -56 - (k == 0) * 6, 3, fill=GOLD) for k in (-14, 0, 14)), poly((-18, -26), (18, -26), (12, 0), (-12, 0), fill='#C06A3E'), s=s)
def can(x, y, turn=0): return at(x, y, path('M-14,-28H14V0H-14Z', TEAL), path('M14,-6L34,-26', w=6), path('M-14,-24q-18,8 0,20', w=4), turn=turn)
TOP = lambda mood, a, b=None, k=dict(WOMAN, s=.95): at(0, 0, p(k, 80, 236, mood=mood, a=a, b=b)) + box(-14, 200, 232, 18, CREAM)
strip('splash',
    [ROOF(), TOP('happy', (130, 130)), flowerpot(160, 201), flowerpot(200, 201, CLAY), can(140, 144, 20), path('M176,142q8,8 8,14', w=3, ink='#5E94B0'), p(ABBU, 380, 450, 'walk', d=-1, mood='happy')],
    [ROOF(), TOP('happy', (150, 140)), flowerpot(180, 201), can(166, 150, 40), ''.join(path(f'M{200+k*9},{170+k*3}Q{236+k*10},{186+k*4} {244+k*9},240', w=4, ink='#5E94B0') for k in range(5)), puddle(290, 452), p(ABBU, 280, 450, d=-1, mood='oh', a=(220, 300), b=(350, 300)), path('M240,250l-14,-12M320,250l14,-14M236,276l-18,2M324,278l16,2', w=4, ink='#5E94B0')],
    [ROOF(), TOP('worry', (118, 130), (112, 132)), flowerpot(180, 201), puddle(330, 452), p(ABBU, 320, 450, d=-1, mood='angry', a=(260, 236), b=(376, 340), nod=-14), ''.join(tears(x, y) for x, y in ((290, 330), (352, 320), (300, 400), (346, 390)))],
    [ROOF(), flowerpot(180, 201), door(20, 400, 70, 150, open=False), p(dict(WOMAN), 170, 450, mood='grin', a=(240, 310)), p(ABBU, 350, 450, d=-1, mood='grin', a=(290, 270)), cup(286, 262, 1.2), path('M318,262Q350,246 386,262L392,320L376,322L372,280Q350,268 330,280L326,318L310,316Z', WHITE, 2.8)])

strip('exam',
    [wall(), door(340, 390, 110, 270, open=True, inside=SKY), p(AMMI, 120, 440, mood='grin', a=(200, 272)), bowl(170, 330), p(STUDENT, 270, 440, d=-1, mood='happy', b=(300, 340)), line((200, 268), (232, 256), w=4), satchel(312, 400, .9, NAVY)],
    [wall('#D9D5B8'), clock(360, 90, 11, 38, 20), desk(200, 440, 150), chair(150, 440), p(STUDENT, 160, 440, 'sit', mood='calm', a=(250, 356), b=(244, 358)), paper(262, 364, 1, 70), pen(252, 344), desk(400, 400, 100)],
    [wall(), window(60, 70), p(STUDENT, 230, 420, 'jump', mood='grin', a=(290, 230), b=(160, 230)), phone(296, 222, 1.3, 10, face=GOLD), spark(296, 222, 46)],
    [wall(), window(320, 60), FLAGS, p(STUDENT, 240, 440, mood='grin', a=(284, 270)), oval(292, 262, 9, fill='#F0A93C', w=2.4), p(AMMI, 370, 440, d=-1, mood='grin', a=(304, 266), b=(320, 340)), p(DADA, 110, 440, mood='grin', b=(180, 320)), sweets(196, 322)])

LIGHTS = path('M0,30Q120,96 240,30Q360,96 480,30', w=2.6) + ''.join(oval(x, 32 + 32 * abs(math.sin(x / 240 * math.pi)), 8, 10, (GOLD, CLAY, TEAL, ROSE)[k % 4], 2.2) for k, x in enumerate(range(15, 480, 30)))
MANDAP = lambda: wall('#F0D2B4', 390, '#D98E73') + LIGHTS
SOFA = lambda x, y, w=220, c=CLAY: box(x, y - 130, w, 100, c, 16) + box(x - 14, y - 66, w + 28, 46, c, 10) + box(x, y - 20, 12, 20, DARKWOOD) + box(x + w - 12, y - 20, 12, 20, DARKWOOD)
strip('wedding',
    [MANDAP(), box(300, 110, 20, 290, GOLD), box(440, 110, 20, 290, GOLD), path('M290,120Q380,40 470,120', w=14, ink=CLAY), p(AMMI, 90, 440, 'walk', mood='grin'), p(ABBU, 210, 440, 'walk', mood='grin', a=(266, 330), b=(250, 340)), gift(268, 340, .9)],
    [MANDAP(), SOFA(230, 430), p(DULHAN, 290, 430, 'sit', mood='happy', d=-1), p(DULHA, 390, 430, 'sit', d=-1, mood='grin'), p(ABBU, 110, 440, mood='grin', a=(180, 320), b=(172, 326)), gift(192, 334, .8)],
    [MANDAP(), p(ABBU, 90, 440, mood='grin', b=(156, 320), a=(140, 268)), curry(168, 316), p(AMMI, 230, 440, mood='grin', b=(296, 320)), rotis(306, 316, 2), p(DADA, 400, 440, d=-1, mood='grin', a=(346, 330)), curry(338, 334, '#D9A441')],
    [MANDAP(), p(YOUTH, 60, 440, mood='grin', a=(110, 330), b=(100, 316)), drum(116, 344, .85), p(DULHAN, 210, 440, mood='grin', a=(260, 210), b=(150, 230)), p(ABBU, 320, 440, 'jump', d=-1, mood='grin', a=(270, 220), b=(376, 230)), p(DIDI, 420, 440, d=-1, mood='grin', a=(390, 200), b=(460, 260)), notes(150, 170), notes(400, 160)])

DASTAR = lambda: wall('#E6C6A8', 330) + window(300, 60) + mat(70, 400, 330, TEAL)
strip('more_food',
    [DASTAR(), p(YOUTH, 130, 430, 'floor', mood='grin', a=(180, 380)), rotis(210, 436, 1), p(DADI, 370, 440, 'floor', d=-1, mood='grin', a=(300, 370)), rotis(292, 440, 5), curry(250, 460)],
    [DASTAR(), p(YOUTH, 130, 430, 'floor', mood='oh', b=(110, 400)), rotis(210, 436, 7), p(DADI, 370, 430, 'floor', d=-1, mood='grin', a=(292, 350)), oval(270, 352, 24, 6, '#EBCB8E', 2.2), path('M262,366q-20,10 -26,22', w=2.4, more='stroke-dasharray="4 8"'), curry(310, 460)],
    [DASTAR(), p(YOUTH, 120, 430, 'floor', mood='worry', a=(190, 330), b=(110, 398), lean=-12), rays(200, 326, 16, 280, 440, 4), plate(210, 440), p(DADI, 370, 430, 'floor', d=-1, mood='happy', a=(300, 360)), rotis(284, 362, 3)],
    [DASTAR(), p(YOUTH, 130, 430, 'floor', mood='grin', a=(196, 340)), oval(202, 332, 9, fill='#F0A93C', w=2.4), p(DADI, 370, 430, 'floor', d=-1, mood='grin', a=(290, 370), b=(300, 376)), sweets(276, 372, 5), plate(200, 446)])

PARTY = lambda: wall('#CFE0DC') + FLAGS
strip('birthday',
    [PARTY(), table(180, 440, 130, 90), cake(245, 338, False), p(BOY, 90, 440, mood='grin', a=(130, 290), b=(120, 296)), balloon(140, 210, CLAY, (128, 290)), balloon(100, 190, GOLD, (124, 292)), p(WOMAN, 390, 440, d=-1, mood='grin', a=(340, 230)), balloon(334, 176, TEAL, (340, 230)), gift(330, 440, .8)],
    [PARTY(), door(20, 390, 120, 280, open=True, inside=SKY), p(GIRL, 110, 440, mood='oh', a=(160, 300), b=(60, 310)), p(BOY, 280, 440, 'jump', d=-1, mood='grin', a=(230, 270), b=(330, 270)), p(WOMAN, 390, 440, d=-1, mood='grin', a=(340, 270), b=(440, 290)), balloon(440, 170, CLAY, (440, 290)), spark(170, 230, 26)],
    [PARTY(), table(200, 440, 130, 90), cake(265, 338, False), p(GIRL, 130, 440, mood='oh', lean=16), path('M190,300h26M190,310h30M192,320h24', w=2.6, ink=GREY), p(BOY, 370, 440, d=-1, mood='grin', a=(330, 300), b=(336, 306)), p(WOMAN, 430, 440, d=-1, mood='grin')],
    [PARTY(), p(GIRL, 200, 440, mood='grin', a=(270, 290), b=(258, 330)), kite(290, 280, 1.3, 14), box(110, 404, 56, 36, PLUM, 2), poly((104, 404), (96, 380), (150, 372), (172, 404), fill=GOLD), p(WOMAN, 410, 440, d=-1, mood='grin'), heart(180, 180, 1.3)])

def baby(x, y, s=1, turn=0): return at(x, y, path('M-40,14Q-50,-20 -14,-22H40Q56,-6 40,16Z', WHITE), oval(-26, -4, 18, 18, TAN), path('M-34,-6q3,3 6,0M-24,-6q3,3 6,0M-30,4q4,3 8,0', w=2), path('M-34,-20q8,-8 14,0', w=3), path('M0,-20Q8,0 0,16M20,-20Q28,0 20,16', w=2), s=s, turn=turn)
strip('new_baby',
    [wall(), window(320, 70), p(DIDI, 190, 440, mood='grin', b=(220, 252), a=(270, 250)), phone(222, 236, 1.1, 14), ring(246, 226), heart(320, 220, 1.4)],
    [wall('#D9E4DC'), window(320, 60), abed(MEENA, 40, 440, 260, 'grin', ROSE), baby(160, 344, .8), p(DIDI, 390, 440, d=-1, mood='grin', a=(320, 330), b=(330, 336)), basket(320, 364, .8)],
    [wall('#D9E4DC'), window(60, 60), p(DIDI, 230, 440, mood='grin', a=(296, 310), b=(200, 326)), baby(248, 306, 1.05, -8), heart(330, 200, 1.4), basket(400, 440, 1)],
    [wall('#D9E4DC'), window(180, 50), chair(60, 440), p(MEENA, 70, 440, 'sit', mood='grin', a=(140, 230)), p(ABBU, 200, 440, mood='grin', a=(250, 210), b=(150, 330)), p(DIDI, 380, 440, d=-1, mood='oh', a=(330, 316), b=(410, 330)), baby(368, 306, 1, 0)])

strip('sick_friend',
    [sky(), tree(380, 350), bench(300, 430, 130), p(BOY, 150, 440, mood='worry', b=(196, 340), a=(190, 346)), ball(204, 340, 15)],
    [wall('#D9A68B', 390, SAND), door(270, 390, 140, 290, open=True, inside='#8A6B50'), p(AMMI, 340, 430, d=-1, mood='happy', a=(290, 290)), p(BOY, 120, 440, mood='happy', a=(170, 340), b=(164, 346)), basket(180, 372, .75)],
    [wall('#E6C6A8'), window(200, 60), abed(LARKA, 40, 440, 280, 'grin', TEAL), p(BOY, 390, 440, d=-1, mood='happy', a=(336, 330), b=(342, 336)), basket(326, 366, .75)],
    [wall('#E6C6A8'), window(200, 50), bed(60, 440, 340), p(LARKA, 150, 396, 'floor', mood='grin', a=(200, 330)), p(BOY, 330, 396, 'floor', d=-1, mood='grin', a=(280, 330)), ''.join(at(x, y, box(-9, -13, 18, 26, WHITE, 2, line=2.2), flat(-3, -4, 6, 8, CLAY), turn=t) for x, y, t in ((204, 320, -16), (216, 322, 6), (276, 320, 10), (228, 380, 60), (246, 384, 100))), basket(440, 440, .8)])

HOMEDOOR = lambda **k: wall('#E7D7B4', 390, SAND) + door(280, 390, 130, 290, **k)
BIGCHAP = lambda x, y, d=1: slipper(x, y, 1.05, d, TEAL)
strip('shoes',
    [HOMEDOOR(open=True, inside='#8A6B50'), p(MARD, 200, 430, mood='happy', d=-1), BIGCHAP(190, 440, -1), BIGCHAP(214, 446, -1), slipper(330, 440), slipper(386, 444), slipper(110, 452, 1, -1, GOLD), slipper(60, 444, 1, -1, GOLD), slipper(300, 462, 1, 1, PLUM), slipper(420, 462, 1, 1, PLUM)],
    [sky(), town(), road(), p(dict(DADA, extra='tash bare'), 110, 450, 'run', mood='shout', a=(180, 260), b=(50, 300)), p(MARD, 360, 450, 'walk', mood='happy'), BIGCHAP(334, 454), BIGCHAP(396, 454)],
    [sky(), town(), road(), p(dict(DADA, extra='tash bare'), 130, 450, mood='worry', a=(196, 380)), p(MARD, 300, 450, d=-1, mood='oh', a=(250, 330), b=(350, 320), nod=-14), BIGCHAP(290, 458, -1), BIGCHAP(318, 462, -1)],
    [sky(), town(), road(), p(dict(DADA, extra='tash bare'), 130, 450, mood='grin', a=(196, 310), b=(186, 330)), BIGCHAP(206, 306), BIGCHAP(200, 330), p(dict(MARD, extra='tash bare'), 320, 450, d=-1, mood='grin', a=(262, 330), b=(360, 236))])

def mop(x, y, to): return line((x, y), to, w=7) + path(f'M{x-28},{y+10}Q{x},{y-20} {x+28},{y+10}Z', CREAM)
HALL = lambda: wall('#CFE0DC', 350, '#D8CDBB') + window(60, 60)
strip('slip',
    [HALL(), puddle(190, 450, 120), bucket(60, 440, 1), p(DADA, 330, 440, d=-1, mood='calm', a=(260, 310), b=(280, 350)), mop(210, 440, (276, 290))],
    [HALL(), puddle(220, 452, 150), bucket(420, 420, .9), p(DIDI, 200, 430, lean=-46, mood='shout', a=(250, 250), b=(80, 330), feet=((280, 420), (300, 390))), basket(330, 330, .8, 2), mango(290, 260), mango(370, 280), mango(390, 220), mango(330, 210), path('M306,430q20,-6 24,-24M320,440q26,-4 32,-24', w=3)],
    [HALL(), puddle(170, 452, 130), p(DIDI, 160, 440, 'floor', mood='sad', a=(230, 340)), mango(60, 446), mango(90, 456), basket(380, 446, .8, 0), p(DADA, 320, 440, d=-1, mood='worry', lean=14, a=(236, 336))],
    [HALL(), p(DIDI, 130, 440, mood='grin', a=(200, 330), b=(192, 336)), basket(214, 372, .95, 5), p(DADA, 320, 440, d=-1, mood='grin', a=(258, 300)), mango(250, 306), mop(420, 440, (400, 260))])

strip('heavy_bag',
    [sky(), road(), tree(60, 350, .9), p(DADI, 180, 450, lean=30, mood='worry', a=(268, 396), b=(256, 400)), sack(284, 454, 1.5), rays(284, 340, 20, 210, 330, 4), tears(256, 270)],
    [sky(), road(), tree(60, 350, .9), p(DADI, 160, 450, mood='oh'), sack(248, 454, 1.5), p(YOUTH, 380, 450, d=-1, mood='grin', a=(312, 356))],
    [sky(), road(), hut(420, 350, .8), p(YOUTH, 300, 450, 'walk', mood='happy', a=(244, 230), b=(250, 236)), sack(248, 252, 1.05), p(DADI, 130, 450, 'walk', mood='grin', a=(190, 290))],
    [sky(), hut(110, 340, 1.25), sack(240, 446, 1.4), p(DADI, 130, 450, mood='grin', a=(206, 304)), mango(262, 296, 1.3), p(YOUTH, 350, 450, d=-1, mood='grin', a=(276, 304)), sun(400, 70)])

CAFE = lambda: wall('#DDE3C8') + LIGHTS
def cafe(food=True): return table(150, 440, 180, 84, DARKWOOD) + (curry(200, 350) + rotis(280, 350, 2) if food else plate(200, 352) + plate(280, 352))
def tea_table(x=150, w=180): return table(x, 440, w, 84, DARKWOOD) + cup(x + 50, 356, .9) + cup(x + w - 50, 356, .9)
strip('bill',
    [CAFE(), chair(90, 440), p(YOUTH, 100, 440, 'sit', mood='grin', a=(176, 330)), oval(180, 324, 13, 5, '#EBCB8E', 2), chair(390, 440, 1, -1), p(MARD, 380, 440, 'sit', d=-1, mood='grin', a=(310, 330)), cafe()],
    [CAFE(), p(MAN, 240, 420, mood='happy', a=(300, 290)), paper(312, 284, 1, 10), chair(70, 440), p(YOUTH, 80, 440, 'sit', mood='oh', a=(150, 310)), chair(410, 440, 1, -1), p(MARD, 400, 440, 'sit', d=-1, mood='oh', a=(340, 310)), cafe(False)],
    [CAFE(), chair(70, 440), p(YOUTH, 90, 440, 'sit', mood='angry', a=(206, 296), lean=14), chair(410, 440, 1, -1), p(MARD, 390, 440, 'sit', d=-1, mood='angry', a=(274, 296), lean=14), paper(240, 296, 1.1, 0), cafe(False), rays(240, 280, 34, 220, 320, 4)],
    [CAFE(), p(MAN, 90, 440, mood='happy', a=(160, 300)), p(YOUTH, 270, 440, d=-1, mood='happy', a=(200, 296)), note(184, 288, 1, turn=-8), p(MARD, 390, 440, d=-1, mood='grin', a=(340, 230)), table(420, 440, 100, 84, DARKWOOD)])

SCHOOLWAY = lambda: sky() + road() + hut(80, 350, .9)
strip('dog_scare',
    [SCHOOLWAY(), p(GIRL, 160, 450, 'walk', mood='happy'), satchel(120, 380, .85, NAVY), dog(370, 440, -1, 1, pose='sleep')],
    [SCHOOLWAY(), p(GIRL, 130, 450, mood='shout', a=(190, 260), b=(74, 260), lean=-14), satchel(70, 446, .85, NAVY), dog(330, 440, -1, 1.15), rays(262, 376, 26, 130, 230, 5)],
    [SCHOOLWAY(), p(GIRL, 100, 450, mood='worry', a=(140, 330), b=(134, 336)), satchel(54, 446, .85, NAVY), p(DADA, 390, 450, d=-1, mood='happy', a=(330, 336)), dog(290, 440, -1, 1)],
    [SCHOOLWAY(), satchel(54, 446, .85, NAVY), dog(270, 440, -1, 1), p(GIRL, 150, 450, mood='grin', lean=14, a=(224, 366)), heart(230, 300, 1.2), p(DADA, 400, 450, d=-1, mood='grin')])

NIGHTROOM = lambda: wall(NIGHTWALL, 390, '#6E6A78') + moon(400, 80)
strip('noise',
    [wall(NIGHTWALL, 390, '#6E6A78'), LIGHTS, speaker(90, 440, 1.2), p(YOUTH, 230, 440, 'jump', mood='grin', a=(280, 220), b=(180, 230)), p(DIDI, 360, 440, 'jump', d=-1, mood='grin', a=(310, 220), b=(410, 230)), notes(130, 190), notes(300, 150)],
    [NIGHTROOM(), abed(MARD, 80, 440, 300, 'angry', TEAL, arms=limb([(150, 380), (152, 344), (132, 346)], CLAY, 12) + limb([(140, 392), (104, 404), (100, 380)], CLAY, 12)), notes(60, 200), notes(180, 170), notes(290, 210), rays(128, 330, 30, 200, 340, 6)],
    [wall(NIGHTWALL, 390, '#6E6A78'), door(250, 390, 150, 300, open=True, inside=GOLD), p(YOUTH, 340, 430, d=-1, mood='worry', a=(300, 280), b=(296, 286)), p(MARD, 130, 440, mood='worry', a=(200, 280)), notes(440, 150)],
    [NIGHTROOM(), abed(MARD, 80, 440, 300, 'sleep', TEAL)])

SHOPQ = lambda: sky() + road() + box(356, 130, 140, 240, CREAM) + awning(346, 110, 150)
strip('queue',
    [SHOPQ(), p(DUKAN, 430, 400, d=-1, mood='happy'), counter(360, 446, 130, 80), p(WOMAN, 280, 450, mood='calm'), p(DADA, 180, 450, mood='calm'), p(DIDI, 80, 450, mood='calm')],
    [SHOPQ(), p(DUKAN, 430, 400, d=-1, mood='oh'), counter(360, 446, 130, 80), p(WOMAN, 210, 450, mood='angry', lean=-8), p(DADA, 125, 450, mood='angry'), p(DIDI, 45, 450, mood='angry'), p(YOUTH, 300, 450, mood='happy', a=(372, 340), lean=10), path('M250,250h-26M250,266h-34M254,282h-26', w=3, ink=GREY)],
    [SHOPQ(), p(DUKAN, 430, 400, d=-1, mood='calm'), counter(360, 446, 130, 80), p(YOUTH, 310, 450, d=-1, mood='worry'), p(WOMAN, 230, 450, mood='angry', d=1, b=(156, 246)), p(DADA, 130, 450, mood='calm'), p(DIDI, 45, 450, mood='calm')],
    [SHOPQ(), p(DUKAN, 430, 400, d=-1, mood='happy'), counter(360, 446, 130, 80), p(WOMAN, 310, 450, mood='grin', a=(370, 340)), p(DADA, 220, 450, mood='happy'), p(DIDI, 135, 450, mood='happy'), p(YOUTH, 50, 450, mood='worry', a=(80, 330), b=(74, 336))])

FRUITSHOP = lambda: sky() + road() + box(310, 140, 150, 230, CREAM) + awning(295, 120, 180)
strip('change',
    [FRUITSHOP(), p(DUKAN, 400, 420, d=-1, mood='grin', a=(330, 300)), counter(320, 446, 150, 76), bananas(430, 366), bananas(312, 300), p(MARD, 180, 450, mood='grin', a=(250, 310))],
    [FRUITSHOP(), p(DUKAN, 400, 420, d=-1, mood='worry', a=(340, 270), b=(462, 270)), counter(320, 446, 150, 76), bananas(390, 366), p(MARD, 180, 450, mood='oh', a=(250, 270)), note(270, 262, 1.6, turn=-8)],
    [sky(), road(), box(20, 140, 130, 230, CREAM), awning(10, 120, 150, TEAL), p(DADA, 80, 420, mood='happy', a=(160, 310)), counter(10, 446, 150, 76), kettle(60, 368, .8), cup(120, 366, .8), p(MARD, 320, 450, d=-1, mood='happy', a=(250, 300)), note(172, 296, .8, turn=-20), note(180, 306, .8, turn=8), coins(196, 324)],
    [FRUITSHOP(), p(DUKAN, 400, 420, d=-1, mood='grin', a=(330, 290)), counter(320, 446, 150, 76), note(322, 280, .8, turn=-10), coins(346, 364), p(MARD, 180, 450, mood='grin', b=(110, 330), a=(230, 330)), bananas(242, 336)])

MENDER = lambda: wall('#CFE0DC') + shelf(290, 110, 160)
strip('broken_phone',
    [sky(), town(), road(), p(LADKI, 190, 450, mood='oh', a=(250, 270), b=(240, 290)), phone(292, 366, 1.2, 40), path('M276,300v28M290,290v30M304,300v24', w=3, ink=GREY)],
    [sky(), town(), road(), p(LADKI, 220, 450, mood='sad', a=(270, 320), b=(264, 326)), phone(280, 302, 1.5, 10, broken=True), tears(250, 270)],
    [MENDER(), p(DUKAN, 370, 420, d=-1, mood='calm', a=(300, 316)), phone(290, 304, 1.4, -8, broken=True), counter(280, 446, 190, 80), phone(420, 352, .9, 90), phone(360, 354, .9, 90), p(LADKI, 130, 450, mood='worry', a=(180, 330), b=(174, 336))],
    [sky(), town(), road(), p(LADKI, 230, 450, 'walk', mood='grin', b=(256, 274), a=(310, 300)), phone(260, 258, 1.1, 14), ring(284, 248)])

SCHOOLBOY = dict(BOY, top=SKY, legs=NAVY)
CLASS = lambda: wall('#D9D5B8') + blackboard(150, 60)
strip('borrow_pen',
    [CLASS(), p(SCHOOLBOY, 130, 440, 'sit', mood='worry', a=(196, 320), b=(176, 354)), pen(202, 308, 40), desk(170, 440, 100), paper(220, 360, 1, 70), p(STUDENT, 330, 440, 'sit', mood='calm', a=(400, 350)), desk(370, 440, 100)],
    [CLASS(), p(SCHOOLBOY, 130, 440, 'sit', mood='happy', a=(250, 300)), desk(150, 440, 90), paper(190, 360, 1, 70), p(STUDENT, 340, 440, 'sit', d=-1, mood='happy'), desk(390, 440, 90)],
    [CLASS(), p(SCHOOLBOY, 130, 440, 'sit', mood='grin', a=(206, 300)), desk(150, 440, 90), paper(190, 360, 1, 70), p(STUDENT, 340, 440, 'sit', d=-1, mood='grin', a=(264, 290)), pen(246, 288, 60), satchel(400, 440, .9, CLAY, open=True)],
    [sky(), hut(110, 350, 1.2), road(), p(SCHOOLBOY, 180, 450, mood='grin', a=(246, 310)), pen(258, 298, 40), p(STUDENT, 340, 450, d=-1, mood='grin', a=(284, 310)), satchel(390, 390, .8, CLAY)])

MARKET = lambda: sky() + town() + road() + box(340, 210, 110, 150, CREAM) + awning(335, 196, 130) + mango(370, 350) + mango(394, 350) + mango(418, 350)
strip('purse',
    [MARKET(), p(WOMAN, 260, 450, 'walk', mood='happy'), basket(306, 372, .7), purse(150, 430), path('M176,330q-20,30 -24,60', w=3, ink=GREY, more='stroke-dasharray="4 8"')],
    [MARKET(), p(LARKA, 200, 450, 'floor', mood='oh', a=(250, 370), b=(244, 376)), purse(262, 384, 1.4, full=True), rays(262, 350, 30, 220, 320, 4)],
    [MARKET(), p(LARKA, 130, 450, 'run', mood='shout', a=(190, 240)), purse(196, 250, 1.1), p(WOMAN, 390, 450, 'walk', mood='calm'), path('M60,300h-30M66,330h-40M60,360h-30', w=3, ink=GREY)],
    [MARKET(), p(WOMAN, 320, 450, d=-1, mood='grin', a=(262, 330)), purse(252, 342, 1.1, full=True), p(LARKA, 160, 450, mood='grin'), heart(240, 230, 1.2)])

TILE = lambda: wall('#E6D8B8') + window(320, 60)
strip('puncture',
    [sky(), road(), tree(70, 350, .9), cycle(270, 450, 1.05), p(YOUTH, 130, 450, mood='worry', a=(206, 350), lean=12), path('M300,456h52', w=5), rays(330, 430, 40, 330, 400, 3)],
    [sky(), road(), tree(400, 350, 1.1), p(BABA, 370, 450, 'floor', d=-1, mood='happy', a=(300, 390)), box(424, 420, 50, 32, NAVY, 3), oval(300, 440, 26, 10, SILVER), cycle(200, 450, .95), p(YOUTH, 80, 450, mood='worry', a=(150, 340))],
    [sky(), road(), tree(400, 350, 1.1), p(BABA, 340, 450, 'floor', d=-1, mood='calm', a=(270, 386), b=(290, 400)), oval(256, 392, 34, fill='none', w=7), oval(256, 392, 8, fill=GREY), oval(256, 440, 46, 16, SILVER), oval(256, 434, 36, 9, '#8CC3D6', 2), box(424, 420, 50, 32, NAVY, 3), p(YOUTH, 90, 450, mood='happy')],
    [sky(), road(), tree(410, 350, 1.1), p(BABA, 400, 450, 'floor', d=-1, mood='grin', a=(340, 350)), cycle(180, 450, 1.05, -1), p(YOUTH, 190, 414, 'sit', d=-1, mood='grin', a=(136, 340), b=(262, 230), feet=((190, 424), (160, 404)))])

strip('too_spicy',
    [TILE(), chair(90, 440), p(YOUTH, 100, 440, 'sit', mood='grin', a=(176, 330)), chair(390, 440, 1, -1), p(MARD, 380, 440, 'sit', d=-1, mood='grin', a=(310, 330)), table(150, 440, 180, 84, DARKWOOD), curry(200, 350, '#C4342B'), curry(284, 350, '#C4342B')],
    [TILE(), chair(90, 440), p(dict(YOUTH, skin='#B5603F'), 100, 440, 'sit', mood='shout', a=(156, 240), b=(50, 260)), tears(146, 268), tears(84, 268), rays(110, 240, 48, 230, 320, 5), chair(390, 440, 1, -1), p(MARD, 380, 440, 'sit', d=-1, mood='oh', a=(320, 310)), table(150, 440, 180, 84, DARKWOOD), curry(200, 350, '#C4342B'), curry(284, 350, '#C4342B')],
    [TILE(), chair(90, 440), p(dict(YOUTH, skin='#B5603F'), 100, 440, 'sit', mood='cry', a=(166, 310)), tears(146, 268), chair(390, 440, 1, -1), p(MARD, 380, 440, 'sit', d=-1, mood='happy', a=(300, 306), lean=8), table(150, 440, 180, 84, DARKWOOD), curry(200, 350, '#C4342B'), bowl(276, 312, TEAL), curry(284, 350, '#C4342B')],
    [TILE(), chair(90, 440), p(YOUTH, 100, 440, 'sit', mood='grin', a=(160, 310), b=(140, 326)), chair(390, 440, 1, -1), p(MARD, 380, 440, 'sit', d=-1, mood='grin', a=(330, 236)), table(150, 440, 180, 84, DARKWOOD), bowl(176, 318, TEAL), curry(220, 350, '#C4342B'), curry(290, 350, '#C4342B')])

FAMILY = lambda ma, mb, mc, aa=None, ab=None, ac=None: p(ABBU, 110, 440, 'floor', mood=ma, a=aa) + p(GIRL, 240, 420, 'floor', mood=mb, a=ab) + p(BOY, 370, 440, 'floor', d=-1, mood=mc, a=ac)
strip('no_salt',
    [KITCHEN(), cooker(310, 440), p(ABBU, 170, 440, mood='grin', a=(266, 262)), line((268, 262), (296, 290), w=5)],
    [TILE(), mat(70, 396, 340, CLAY), FAMILY('happy', 'worry', 'oh', (150, 340), (270, 350), (326, 356)), curry(170, 440), curry(250, 444), curry(320, 440), oval(152, 334, 11, 4, '#EBCB8E', 2)],
    [TILE(), mat(70, 396, 340, CLAY), FAMILY('oh', 'happy', 'worry', None, (290, 320), None), line((292, 306), (296, 288), ink=BROWN, w=6), line((290, 304), (282, 290), ink=BROWN, w=6), curry(170, 440), curry(250, 444), curry(320, 440), spark(290, 278, 20)],
    [TILE(), mat(70, 396, 340, CLAY), FAMILY('grin', 'grin', 'grin', (168, 366), (290, 350), (320, 340)), at(176, 372, box(-9, -22, 18, 26, WHITE, 4, line=2.4), box(-9, 0, 18, 8, TEAL, 2, line=2.4), turn=-20), ''.join(dot(174 + k * 7 % 22, 392 + k * 9, 2.4, fill=INK) for k in range(4)), curry(180, 440), curry(250, 444), curry(320, 440)])

TAJ = lambda: sky(y=300) + taj(240, 306, 1.2)
strip('photo',
    [TAJ(), p(AMMI, 130, 450, mood='grin', a=(180, 240)), p(GIRL, 240, 450, 'jump', mood='grin', a=(280, 260), b=(196, 260)), p(ABBU, 350, 450, d=-1, mood='grin')],
    [TAJ(), p(AMMI, 60, 450, mood='happy'), p(GIRL, 130, 450, mood='happy'), p(ABBU, 220, 450, mood='happy', a=(284, 310)), phone(296, 302, 1.2, 20), p(MAN, 380, 450, d=-1, mood='happy', a=(316, 310))],
    [TAJ(), p(AMMI, 60, 450, mood='grin'), p(GIRL, 135, 450, mood='grin', a=(166, 280)), p(ABBU, 210, 450, mood='grin'), p(MAN, 410, 450, d=-1, mood='calm', a=(350, 232), b=(354, 246)), phone(344, 226, 1.3, 90)],
    [TAJ(), cow(400, 440, -1, 1.1), p(AMMI, 70, 450, mood='grin'), p(GIRL, 160, 450, mood='grin', a=(196, 340)), p(ABBU, 260, 450, d=-1, mood='grin', a=(208, 316), b=(216, 326)), phone(200, 312, 1.4, -10)])

PARK = lambda: sky(y=340) + tree(60, 350, 1) + tree(430, 340, .8)
strip('introduce',
    [PARK(), at(330, 380, p(dict(YOUTH, s=.62), 0, 0, d=-1, mood='grin', b=(34, -150))), p(LADKI | dict(s=1.1, big=1), 80, 450, 'walk', mood='happy'), p(DIDI, 190, 450, 'walk', mood='grin', a=(240, 230))],
    [PARK(), p(LADKI | dict(s=1.1, big=1), 90, 450, mood='happy'), p(DIDI, 230, 450, mood='grin', b=(154, 290), a=(290, 320)), p(YOUTH, 380, 450, d=-1, mood='happy')],
    [PARK(), p(DIDI, 240, 430, mood='grin'), p(LADKI | dict(s=1.1, big=1), 130, 450, mood='grin', a=(238, 312), lean=6), p(YOUTH, 350, 450, d=-1, mood='grin', a=(248, 312), lean=6)],
    [PARK(), p(DIDI, 240, 430, 'sit', mood='grin', a=(290, 300)), chair(60, 440), p(LADKI | dict(s=1.1, big=1), 80, 440, 'sit', mood='grin', a=(150, 300)), chair(400, 440, 1, -1), p(YOUTH, 390, 440, 'sit', d=-1, mood='grin', a=(330, 290)), table(150, 440, 180, 80), cup(190, 360), cup(246, 360), cup(300, 360)])

STREET = lambda: sky() + town() + road()
strip('old_friend',
    [STREET(), p(MARD, 280, 450, 'walk', mood='calm'), p(SAHAB, 200, 450, 'walk', d=-1, mood='calm')],
    [STREET(), p(MARD, 350, 450, d=-1, mood='oh', a=(290, 280)), p(SAHAB, 130, 450, mood='oh', a=(190, 280)), spark(240, 220, 26)],
    [STREET(), p(SAHAB, 214, 450, mood='grin', a=(300, 310)), p(MARD, 268, 450, d=-1, mood='grin', a=(184, 300), b=(200, 330)), heart(240, 180, 1.4)],
    [wall('#CFE0DC'), awning(10, 40, 450), chair(90, 440), p(SAHAB, 100, 440, 'sit', mood='grin', a=(176, 310)), chair(390, 440, 1, -1), p(MARD, 380, 440, 'sit', d=-1, mood='grin', a=(330, 236)), tea_table()])

def shutters(x, y, open=False): return (window(x, y, 110, 100, SKY, False) + poly((x, y), (x - 34, y - 12), (x - 34, y + 112), (x, y + 100), fill=TEAL) + poly((x + 110, y), (x + 144, y - 12), (x + 144, y + 112), (x + 110, y + 100), fill=TEAL) + cloud(x + 50, y + 50, .5)) if open else window(x, y, 110, 100, TEAL, False) + line((x + 55, y), (x + 55, y + 100)) + dot(x + 46, y + 52, 4, fill=GOLD) + dot(x + 64, y + 52, 4, fill=GOLD)
def drops(x, y): return tears(x - 26, y) + tears(x + 24, y + 6)
strip('too_hot',
    [wall(), fan(240), shutters(300, 130), mat(60, 400, 350, TEAL), p(DADA, 110, 440, 'floor', mood='sad', b=(120, 330)), drops(110, 306), p(WOMAN, 240, 440, 'floor', mood='worry', a=(290, 320)), at(296, 306, oval(0, -14, 20, 24, GOLD, 2.6), line((0, 8), (0, 28), w=5)), drops(240, 306), p(BOY, 370, 440, 'floor', d=-1, mood='sad'), drops(370, 330)],
    [wall(), fan(300), switch(110, 240), p(BOY, 230, 440, d=-1, mood='worry', a=(148, 268)), drops(230, 270), rays(300, 64, 44, 30, 150, 4)],
    [wall(), fan(110), shutters(260, 130, True), p(WOMAN, 180, 440, mood='happy', a=(236, 200), b=(240, 226)), path('M286,190q-20,8 -40,0t-40,0M290,216q-26,8 -44,0', w=3, ink=WHITE)],
    [wall(), fan(170, on=True), shutters(310, 120, True), mat(60, 400, 350, TEAL), p(DADA, 110, 440, 'floor', mood='grin'), p(WOMAN, 240, 440, 'floor', mood='grin', a=(290, 340)), p(BOY, 370, 440, 'floor', d=-1, mood='grin', a=(330, 300), b=(410, 300))])

ROOM = lambda: wall('#D9E4DC') + window(330, 60)
strip('wake_up',
    [ROOM(), sun(385, 105, 20), abed(LARKA, 40, 440, 280, 'sleep', TEAL), p(WOMAN, 390, 440, d=-1, mood='happy', lean=12, a=(300, 360))],
    [ROOM(), sun(385, 105, 20), abed(LARKA, 40, 440, 280, c=TEAL, hidden=True), p(WOMAN, 390, 440, d=-1, mood='oh', a=(330, 330), b=(440, 330))],
    [ROOM(), sun(385, 105, 20), clock(220, 110, 8), bed(40, 440, 280), p(LARKA, 150, 392, mood='shout', a=(200, 200), b=(100, 200)), p(WOMAN, 390, 440, d=-1, mood='angry', a=(330, 216))],
    [ROOM(), door(20, 390, 120, 280, open=True, inside=SKY), clock(220, 110, 8, minute=20), p(LARKA, 150, 440, 'run', d=-1, mood='worry', b=(200, 330), a=(100, 330)), satchel(206, 372, .8, CLAY), shoe(108, 442, -1), p(WOMAN, 390, 440, d=-1, mood='shout', a=(320, 290)), shoe(308, 290, -1)])

TEACHER = dict(AMMI, top=PLUM)
strip('homework',
    [CLASS(), p(STUDENT, 180, 440, mood='happy', a=(250, 310)), book(262, 300, TEAL), p(TEACHER, 360, 440, d=-1, mood='happy', a=(290, 300)), p(SCHOOLBOY, 70, 440, mood='worry')],
    [CLASS(), p(SCHOOLBOY, 190, 440, 'floor', mood='oh', a=(260, 360), b=(130, 360)), satchel(290, 440, 1.3, CLAY, open=True), rays(290, 376, 24, 210, 330, 4), desk(380, 440, 110)],
    [CLASS(), p(SCHOOLBOY, 180, 440, mood='sad', nod=22, a=(204, 350), b=(196, 354)), p(TEACHER, 340, 440, d=-1, mood='calm', a=(286, 330)), desk(400, 440, 110)],
    [CLASS(), p(SCHOOLBOY, 170, 440, 'jump', mood='grin', a=(232, 280), b=(120, 280)), book(244, 268, TEAL), p(TEACHER, 350, 440, d=-1, mood='grin', a=(300, 250), b=(306, 262)), spark(244, 268, 40)])

CLOTHES = ((110, CLAY), (190, SKY), (280, GOLD))
YARD = lambda top=SKY: sky(top) + hut(400, 350, .95)
strip('washing',
    [YARD(), sun(70, 70), washing(190, CLOTHES, ends=(40, 330)), line((40, 170), (40, 420), w=7), line((330, 170), (330, 420), w=7), p(WOMAN, 410, 450, d=-1, mood='happy', a=(344, 250)), bucket(330, 452, .9)],
    [YARD('#A9B7BF'), cloud(110, 80, 1.3, '#7C878E'), cloud(260, 60, 1.2, '#8F9AA0'), washing(200, CLOTHES, ends=(40, 330)), line((40, 180), (40, 420), w=7), line((330, 180), (330, 420), w=7), p(DIDI, 230, 456, mood='shout', a=(280, 206), b=(170, 330)), p(WOMAN, 400, 450, d=-1, mood='oh', nod=-12)],
    [YARD('#A9B7BF'), cloud(110, 70, 1.3, '#7C878E'), cloud(280, 56, 1.3, '#7C878E'), line((40, 180), (40, 420), w=7), p(DIDI, 160, 450, 'run', mood='shout', a=(210, 310), b=(200, 330)), path('M176,320q40,-26 66,0l10,44q-44,20 -84,-4Z', CLAY, 2.8), p(WOMAN, 330, 450, 'run', mood='worry', a=(380, 310), b=(370, 330)), path('M346,320q40,-26 66,0l10,44q-44,20 -84,-4Z', GOLD, 2.8), rain(1)],
    [wall(), window(300, 50, 130, 110, '#A9B7BF', False), ''.join(line((310 + k * 23 % 116, 60 + k * 31 % 80), (305 + k * 23 % 116, 78 + k * 31 % 80), ink='#5E94B0', w=3) for k in range(12)), washing(120, ((70, CLAY), (150, SKY), (230, GOLD)), ends=(0, 290)), p(WOMAN, 140, 440, 'floor', mood='grin', a=(196, 340)), cup(204, 334, 1.1), p(DIDI, 350, 440, 'floor', d=-1, mood='grin', a=(296, 340)), cup(286, 334, 1.1)])

strip('parcel',
    [HOMEDOOR(open=True, inside='#8A6B50'), p(WOMAN, 350, 430, d=-1, mood='oh', a=(296, 300)), p(POST, 130, 440, mood='happy', a=(210, 330), b=(196, 336)), carton(222, 350, 1.1)],
    [HOMEDOOR(open=True, inside='#8A6B50'), p(WOMAN, 330, 440, d=-1, mood='worry', a=(260, 330), b=(276, 336)), carton(262, 346, 1.1), p(POST, 100, 440, mood='oh', a=(150, 300)), rays(330, 210, 44, 230, 310, 4)],
    [wall('#E7D7B4', 390, SAND), door(20, 390, 100, 250, c=CLAY), door(360, 390, 100, 250, open=False), p(WOMAN, 320, 440, d=-1, mood='happy', a=(244, 260)), p(POST, 200, 440, d=-1, mood='happy', a=(140, 330), b=(150, 336)), carton(140, 346, 1.1)],
    [wall('#E7D7B4', 390, SAND), door(20, 390, 120, 290, c=CLAY, open=True, inside='#8A6B50'), p(DADA, 130, 430, mood='grin', a=(200, 330), b=(190, 336)), carton(206, 346, 1.1), p(POST, 360, 440, d=-1, mood='grin', a=(310, 230)), heart(180, 180, 1.2)])

HAWK = lambda: sky() + town() + road()
CART = lambda: shawl(30, 330, TEAL, .8) + shawl(80, 330, PLUM, .8) + box(0, 320, 116, 12, WOOD)
strip('hawker',
    [HAWK(), CART(), p(DUKAN, 170, 450, mood='grin', a=(238, 270), b=(230, 280)), shawl(258, 266, ROSE, 1), p(WOMAN, 380, 450, d=-1, mood='happy')],
    [HAWK(), CART(), p(DUKAN, 170, 450, mood='worry', a=(238, 300)), shawl(238, 296, ROSE, 1), p(WOMAN, 350, 450, 'walk', mood='calm', b=(290, 240)), rays(286, 230, 16, 160, 300, 4)],
    [HAWK(), p(DUKAN, 140, 450, 'run', mood='shout', a=(206, 270)), shawl(216, 266, ROSE, 1), path('M60,280h-34M66,310h-44M60,340h-34', w=3, ink=GREY), p(WOMAN, 370, 450, d=-1, mood='oh')],
    [HAWK(), CART(), p(DUKAN, 180, 450, mood='grin', a=(244, 290)), note(258, 280, 1, turn=-10), p(WOMAN, 350, 450, d=-1, mood='grin', a=(300, 340)), path('M316,264Q350,248 386,264L396,336L372,338L370,288Q350,272 330,288L328,338L304,336Z', ROSE, 2.8), path('M308,322h20M374,322h20', w=3, ink=GOLD)])

PRETTY = dict(DIDI, top=ROSE, over=GOLD); SAHELI = dict(WOMAN, style='bun', wear='kameez', top=MINT, legs=CREAM, over=TEAL, extra='')
strip('compliment',
    [wall('#D9E4DC'), mirror(280, 420, 140, 320), at(350, 0, at(0, 0, p(PRETTY, 0, 440, d=-1, mood='grin'), s=.92)), p(PRETTY, 170, 440, mood='grin', a=(216, 280)), spark(110, 260, 22)],
    [sky(), town(), road(), p(PRETTY, 150, 450, mood='happy', a=(170, 340)), p(SAHELI, 330, 450, d=-1, mood='oh', a=(260, 290), b=(376, 290)), spark(230, 230, 24)],
    [wall('#E6D8B8'), line((190, 130), (470, 130), w=6), ''.join(at(x, 130, path('M0,0q-8,10 0,14L-40,34l10,24l14,-8v92h32v-92l14,8l10,-24Z', c, 2.8)) for x, c in ((240, TEAL), (330, ROSE), (420, GOLD))), p(SAHELI, 140, 440, mood='grin', a=(206, 250)), p(dict(DUKAN), 400, 420, d=-1, mood='happy', a=(340, 300)), counter(330, 446, 150, 76)],
    [sky(), town(), road(), p(PRETTY, 170, 450, mood='grin', a=(220, 250)), p(dict(SAHELI, top=ROSE, over=GOLD), 310, 450, d=-1, mood='grin', a=(262, 250)), heart(240, 200, 1.5)])

HOMEFLOOR = lambda: wall() + window(320, 60) + mat(70, 400, 330, TEAL)
strip('quarrel',
    [HOMEFLOOR(), p(BOY, 130, 440, mood='angry', a=(204, 326), b=(196, 330), lean=-14), p(GIRL, 340, 440, d=-1, mood='angry', a=(268, 326), b=(276, 330), lean=-14), toycar(236, 340, 1.1)],
    [HOMEFLOOR(), p(BOY, 110, 440, mood='cry', a=(130, 290)), tears(138, 290), p(GIRL, 370, 440, d=-1, mood='cry', a=(350, 290)), tears(342, 290), toycar(220, 446, 1.2, broken=True), oval(290, 440, 10, fill=INK), rays(290, 440, 18, 200, 340, 4)],
    [HOMEFLOOR(), p(DADA, 240, 440, 'floor', mood='calm', a=(280, 366), b=(230, 380)), toycar(258, 390, 1, broken=True), oval(292, 366, 9, fill=INK), p(BOY, 110, 440, mood='happy'), p(GIRL, 380, 440, d=-1, mood='happy')],
    [HOMEFLOOR(), p(BOY, 110, 440, 'floor', mood='grin', a=(170, 380)), p(GIRL, 370, 440, 'floor', d=-1, mood='grin', a=(310, 380)), toycar(240, 446, 1.2), path('M186,430h-20M186,440h-28', w=3, ink=GREY), p(DADA, 440, 420, d=-1, mood='grin')])

SCHOOL = lambda: sky(y=340) + box(110, 130, 260, 212, '#E2B98A') + poly((90, 132), (240, 60), (390, 132), fill=CLAY) + box(210, 240, 60, 102, TEAL) + box(136, 170, 44, 48, SKY) + box(300, 170, 44, 48, SKY) + path('M240,60V20', w=5) + poly((240, 20), (280, 32), (240, 44), fill=GOLD)
KID3 = dict(LARKA, top=PLUM)
strip('first_day',
    [SCHOOL(), p(AMMI, 130, 450, mood='worry', a=(180, 340)), p(LADKI, 200, 450, d=-1, mood='cry', a=(164, 330), b=(158, 340)), tears(196, 292), tears(170, 296)],
    [SCHOOL(), p(AMMI, 60, 450, mood='happy'), p(LADKI, 160, 450, mood='oh'), p(DIDI, 330, 450, 'floor', d=-1, mood='grin', a=(262, 350), b=(270, 360)), ball(250, 346, 18)],
    [SCHOOL(), p(LADKI, 240, 450, 'jump', mood='grin', a=(280, 260), b=(200, 260)), ball(250, 210, 18), p(SCHOOLBOY, 100, 450, mood='grin', a=(150, 260), b=(60, 280)), p(GIRL, 380, 450, d=-1, mood='grin', a=(336, 260), b=(420, 280))],
    [SCHOOL(), p(AMMI, 70, 450, mood='oh', a=(130, 300)), p(LADKI, 240, 450, d=-1, mood='grin', a=(186, 260)), rays(180, 248, 16, 160, 300, 4), ball(290, 440, 18), p(SCHOOLBOY, 350, 450, d=-1, mood='grin'), p(GIRL, 430, 450, d=-1, mood='grin', a=(400, 260))])

NIGHTBED = lambda: NIGHTROOM() + bed(60, 440, 340)
TABLELAMP = lambda lit: (dot(440, 270, 70, fill='#FFE9A8" opacity=".35') if lit else '') + table(410, 440, 60, 80) + line((440, 350), (440, 296), w=6) + poly((414, 300), (466, 300), (454, 260), (426, 260), fill=GOLD if lit else GREY)
strip('goodnight',
    [NIGHTBED(), TABLELAMP(True), p(LARKA, 150, 396, 'floor', mood='grin', a=(206, 280)), path('M84,394Q150,356 236,384L380,390V420H84Z', TEAL), p(DADI, 330, 450, d=-1, mood='happy', a=(270, 300))],
    [NIGHTBED(), TABLELAMP(True), p(LARKA, 130, 396, 'floor', mood='oh', a=(160, 340)), path('M64,394Q130,362 210,384L220,420H64Z', TEAL), p(DADI, 300, 396, 'floor', d=-1, mood='shout', a=(240, 230), b=(356, 230)), spark(206, 220, 22)],
    [NIGHTBED(), TABLELAMP(True), p(LARKA, 130, 396, 'floor', mood='oh', a=(220, 330)), path('M64,394Q130,362 210,384L220,420H64Z', TEAL), p(DADI, 300, 396, 'floor', d=-1, mood='sleep', nod=20)],
    [NIGHTROOM(), TABLELAMP(False), abed(DADI, 60, 440, 340, 'sleep', TEAL), p(LARKA, 250, 450, d=-1, mood='grin', a=(196, 346), b=(200, 352))])

CITY = lambda: sky() + ''.join(box(x, 330 - h, w, h, c) + ''.join(box(x + 12 + i * 26, 330 - h + 16 + j * 34, 14, 18, SKY, line=2) for i in range((w - 10) // 26) for j in range((h - 20) // 34)) for x, w, h, c in ((10, 90, 270, '#A9B7BF'), (110, 70, 210, '#CFC6A5'), (300, 80, 290, '#8FA3B0'), (390, 90, 230, '#D9A68B'))) + road()
FLATROOF = lambda: sky() + box(200, 250, 300, 240, '#D9A68B') + box(190, 236, 320, 18, CREAM) + window(330, 310, 80, 70)
strip('bad_line',
    [wall(), window(320, 70), p(WOMAN, 200, 440, mood='oh', a=(262, 260)), phone(272, 246, 1.4, 10), rays(200, 196, 44, 230, 310, 4)],
    [CITY(), car(90, 440, .8), p(MARD, 240, 450, mood='shout', b=(268, 246), a=(310, 300)), phone(270, 230, 1.1, 14), ring(300, 236), car(420, 456, .7, -1, TEAL)],
    [FLATROOF(), ladder(180, 470, 250), p(WOMAN, 170, 400, mood='worry', a=(232, 140), b=(190, 290)), phone(238, 126, 1.4, 14), rays(238, 120, 28, 210, 330, 4)],
    [FLATROOF(), sun(80, 80), p(WOMAN, 320, 238, 'floor', mood='grin', b=(344, 130), a=(390, 140)), phone(348, 118, 1.1, 14), ring(376, 124), heart(420, 80, 1.3)])
