"""Sixteen busy pictures to talk about. They are our own, set in places a South Asian speaker knows.

Each is full of people who are all up to something, and has at least two small troubles in it, so that there is a "why" to ask about. The comment says what has to be seen:
core/src/texts/sittings.txt asks about just that. Change the two together.
"""
from kit import *
from stories import ABBU, AMMI, BABA, BOY, DADA, DADI, DIDI, GIRL, LADKI, LARKA, MAN, NANI, POST, SEW, WOMAN, YOUTH, shirt, wheel

W, H = 960, 720
CHILDREN = [id(k) for k in (GIRL, LADKI, BOY, LARKA)]
BABY = look(BROWN, BLACK, 'short', 'frock', GOLD, big=1.35)
DOCTOR = look(TAN, BLACK, 'bun', 'kurta', WHITE, NAVY, extra='glasses')
GUARD = look(BROWN, BLACK, 'cap', 'shirt', NAVY, NAVY, over=NAVY, extra='tash')
COOLIE = look(DEEP, BLACK, 'turban', 'kurta', CLAY, CREAM, over=CLAY, extra='tash')
COOK = look(BROWN, BLACK, 'cap', 'shirt', WHITE, NAVY, over=WHITE, extra='tash')
BRIDE = look(TAN, BLACK, 'veil', 'kameez', CLAY, CLAY, over='#D8483A', extra='bindi')
GROOM = look(BROWN, BLACK, 'turban', 'kurta', CREAM, WHITE, over=CLAY, extra='tash')

def P(k, x, y, s=.8, pose='stand', d=1, mood='happy', a=None, b=None, more='', feet=None, **kw):
    """Somebody whose feet are at (x, y), [s] as large as life. Hands and feet are given from there: how far in front, and how high up. A child is smaller by itself."""
    s = s * (.76 if id(k) in CHILDREN else 1)
    hand = lambda h: h and (x + d * h[0] * s, y - h[1] * s)
    k = dict(k, s=s, extra=k['extra'] + ' ' + more)
    return person(k, x, y, pose, d=d, mood=mood, a=hand(a), b=hand(b), feet=feet and tuple(map(hand, feet)), **kw)
def lie(k, x, y, s=.8, cover=TEAL, mood='sleep'):
    """Somebody asleep on their back, with the head to the right of [x]."""
    return at(x, y, person(dict(k, s=1), 0, 0, turn=-90, mood=mood, d=1), path('M-120,-30Q-40,-58 8,-32V14H-120Z', cover), s=s, flip=True)

# ---- Backgrounds.
def outside(y=400, top=SKY, ground=GRASS): return flat(0, 0, W, H, top) + flat(0, y, W, H - y, ground) + line((-5, y), (W + 5, y))
def inside(c='#EBCB9C', y=430, floor=SAND): return flat(0, 0, W, H, c) + flat(0, y, W, H - y, floor) + line((-5, y), (W + 5, y))
def houses(y=330, s=1): return at(0, y, town(0), s=s) + at(480 * s, y, town(0, ('#CFC6A5', '#E8C79A', '#D9A68B')), s=s)
def strip(y, h, c='#A9A39B', dashes=True): return flat(0, y, W, h, c) + line((-5, y), (W + 5, y)) + line((-5, y + h), (W + 5, y + h)) + (''.join(flat(x, y + h / 2 - 3, 50, 7, CREAM) for x in range(20, W, 120)) if dashes else '')
def flags(y=30, dip=50, n_=20): return path(f'M0,{y}Q{W/2},{y+2*dip} {W},{y}', w=2.6) + ''.join((lambda x, t: poly((x, y + 4 * dip * t * (1 - t)), (x + 30, y + 4 * dip * t * (1 - t)), (x + 15, y + 36 + 4 * dip * t * (1 - t)), fill=(CLAY, GOLD, TEAL, PLUM)[k % 4], w=2.2))(W * (k + .2) / n_, (k + .5) / n_) for k in range(n_))
def drops(k=150, y0=0, y1=H, seed=0): return ''.join(line((x, y), (x - 8, y + 24), ink='#5E94B0', w=2.6) for i in range(k) for x, y in [((i * .618034 + seed) % 1 * W, y0 + (i * .754878 + seed) % 1 * (y1 - y0))])

# ---- Things the stories had no need of.
def awning(x, y, w, h=46, a=CLAY, b=CREAM): k = max(4, int(w // 34)); u = w / k; return ''.join(path(f'M{n(x+i*u)},{y}h{n(u)}v{h}a{n(u/2)},{n(u/2.4)} 0 0,1 {n(-u)},0Z', a if i % 2 == 0 else b, 2.6) for i in range(k))
def pile(x, y, c, w=5, r=11, rows=3): return ''.join(oval(x + (i - (w - j - 1) / 2) * r * 1.9, y - j * r * 1.6, r, fill=c, w=2.4) for j in range(rows) for i in range(w - j))
def crate(x, y, w=90, h=34): return box(x, y - h, w, h, '#C99A5B', 2, line=2.6) + line((x, y - h / 2), (x + w, y - h / 2), w=2)
def cart(x, y, w=190, s=1): return at(x, y, box(-w / 2, -92, w, 16, WOOD, 3), line((w / 2, -84), (w / 2 + 34, -96), w=6), *[oval(a, -30, 30, fill='none', w=6) + path(f'M{a-28},-30h56M{a},-58v56', w=2.4) for a in (-w * .28, w * .28)], line((-w * .28, -76), (-w * .28, -30), w=5), line((w * .28, -76), (w * .28, -30), w=5), s=s)
def hen(x, y, d=1, s=1, c=WHITE): return at(x, y, line((-4, -8), (-6, 0), w=2.4) + line((6, -8), (6, 0), w=2.4), path('M-30,-34Q-22,-4 6,-6Q24,-8 24,-34Q30,-46 22,-48Q10,-48 8,-32Q-8,-24 -30,-34Z', c), path('M12,-48q0,-9 6,-5q4,-8 7,1q5,0 1,6Z', CLAY, 2), poly((26, -42), (34, -38), (26, -36), fill=GOLD, w=2), dot(19, -42, 2), path('M-14,-24q10,8 18,-2', w=2), s=s, flip=d < 0)
def chick(x, y, d=1): return at(x, y, oval(0, -9, 9, 8, '#F4D35E', 2.2), oval(8, -18, 6, 6, '#F4D35E', 2.2), dot(10, -19, 1.4), line((14, -17), (18, -16), w=2.4, ink=CLAY), flip=d < 0)
def cat(x, y, d=1, s=1, c='#D98E4A', mouth='', sleep=False):
    if sleep: return at(x, y, path('M-40,0Q-46,-34 0,-34Q42,-34 40,0Z', c), oval(28, -14, 15, 13, c), poly((18, -24), (20, -36), (28, -26), fill=c, w=2.4), poly((32, -26), (40, -34), (40, -20), fill=c, w=2.4), path('M22,-13q3,3 6,0M32,-13q3,3 6,0', w=2), path('M-38,-4q-10,12 24,4', w=8) + path('M-38,-4q-10,12 24,4', w=4, ink=c), s=s, flip=d < 0)
    return at(x, y, path('M-30,-14q-26,-6 -20,-44', w=9), path('M-30,-14q-26,-6 -20,-44', w=4.5, ink=c), path('M-32,0Q-40,-44 4,-44Q26,-40 26,0Z', c), poly((8, -64), (10, -82), (22, -72), fill=c), poly((28, -72), (40, -80), (40, -62), fill=c), oval(24, -56, 19, 17, c), dot(20, -58, 2.4), dot(33, -58, 2.4), path('M22,-49q5,4 9,0', w=2), path('M4,-54h-12M6,-50l-12,4', w=1.6), mouth, s=s, flip=d < 0)
def buffalo(x, y, d=1, s=1): return at(x, y, path('M-90,4Q-84,-44 0,-44Q60,-44 74,4Z', '#5A5450'), limb([(40, -24), (74, -46)], '#5A5450', 26), path('M54,-58Q70,-84 100,-60L108,-34Q96,-18 74,-24Q56,-30 54,-58Z', '#5A5450'), path('M62,-68Q40,-92 26,-70M84,-72Q104,-100 116,-76', w=7), dot(86, -52, 3, fill=WHITE), path('M96,-34l8,-2', w=2.4), s=s, flip=d < 0)
def shelf(x, y, w=180): return box(x, y, w, 10, WOOD, 2) + line((x + 14, y + 10), (x + 14, y + 26), w=4) + line((x + w - 14, y + 10), (x + w - 14, y + 26), w=4)
def jar(x, y, c=CLAY, s=1): return at(x, y, box(-13, -34, 26, 34, SILVER, 5, line=2.6), flat(-11, -20, 22, 18, c, 4), box(-11, -42, 22, 9, WOOD, 2, line=2.4), s=s)
def bottle(x, y, c=TEAL, s=1): return at(x, y, path('M-9,0V-26Q-9,-32 -4,-34V-44H4V-34Q9,-32 9,-26V0Z', c, 2.4), flat(-7, -20, 14, 10, WHITE), s=s)
def plate(x, y, w=26, food=GOLD): return oval(x, y, w, w * .28, SILVER, 2.4) + (path(f'M{x-w*.55},{y-2}q{w*.55},{-w*.8} {w*1.1},0Z', food, 2.2) if food else '')
def sign(x, y, w=120, h=40, c=TEAL): return box(x, y, w, h, c, 5)
def plane(x, y, s=1, turn=0): return at(x, y, poly((-24, 8), (26, -8), (-8, 14), fill=WHITE, w=2.4), poly((-24, -6), (26, -8), (-14, 4), fill=WHITE, w=2.4), s=s, turn=turn)
def book(x, y, c=CLAY, s=1, turn=0): return at(x, y, path('M0,0Q-14,-8 -26,-2V-22Q-14,-28 0,-20Q14,-28 26,-22V-2Q14,-8 0,0Z', WHITE, 2.4), path('M0,0V-20', w=2), path('M-26,-2Q-14,-8 0,0Q14,-8 26,-2', w=4, ink=c), s=s, turn=turn)
def phone(x, y, s=1): return at(x, y, box(-6, -10, 12, 20, INK, 2, line=2), flat(-3.5, -7, 7, 13, SKY), s=s)
def boat(x, y, w=200, c=WOOD): return path(f'M{x-w/2},{y-34}Q{x},{y-14} {x+w/2},{y-34}Q{x+w*.36},{y+12} {x},{y+12}T{x-w/2},{y-34}Z', c)
def ripples(*pts, c=WHITE): return ''.join(path(f'M{x},{y}q12,-9 24,0t24,0', w=2.8, ink=c) for x, y in pts)
def coach(x, y, w=300, c=TEAL, faces=()): return box(x, y - 170, w, 150, c, 8) + flat(x + 2, y - 74, w - 4, 10, CREAM) + ''.join(box(x + 16 + i * 62, y - 152, 46, 50, SKY, 4) for i in range(int((w - 70) // 62))) + ''.join(oval(x + 39 + i * 62, y - 122, 13, fill=TAN, w=2.4) + path(f'M{x+26+i*62},{y-124}q13,-22 26,0Z', BLACK, 2) + dot(x + 35 + i * 62, y - 121, 1.8) + dot(x + 44 + i * 62, y - 121, 1.8) for i in faces) + box(x + w - 54, y - 150, 38, 130, NAVY, 3) + ''.join(oval(a, y - 16, 16, fill='#3B3533') for a in (x + 44, x + 84, x + w - 84, x + w - 44))
def lorry(x, y, s=1, d=1, c=CLAY): return at(x, y, box(-190, -130, 250, 100, c, 4), box(60, -160, 100, 130, GOLD, 12), box(84, -144, 60, 48, SKY, 5), ''.join(path(f'M{a},-80l14,-18l14,18l-14,18Z', GOLD if k % 2 else MINT, 2.4) for k, a in enumerate(range(-174, 44, 44))), *[oval(a, -28, 28, fill='#3B3533') + oval(a, -28, 11, fill=GREY) for a in (-130, 104)], oval(158, -52, 7, fill=WHITE), s=s, flip=d < 0)
def rickshaw(x, y, s=1, d=1): return at(x, y, path('M-80,-26V-100Q-76,-134 -40,-134H40Q66,-134 78,-70L88,-26Z', GOLD), path('M-80,-84V-100Q-76,-134 -40,-134H40Q58,-134 70,-94Z', TEAL), box(-52, -92, 56, 44, '#4B3A30', 4), box(16, -92, 44, 40, SKY, 4), *[oval(a, -20, 20, fill='#3B3533') + oval(a, -20, 8, fill=GREY) for a in (-50, 62)], s=s, flip=d < 0)
def well(x, y, s=1): return at(x, y, box(-52, -170, 10, 170, WOOD), box(42, -170, 10, 170, WOOD), box(-62, -180, 124, 12, WOOD, 3), line((0, -168), (0, -92), w=3), at(0, -46, bucket(0, 0, .7)), path('M-60,-46V0Q0,18 60,0V-46Z', STONE), oval(0, -46, 60, 13, '#5C574F'), path('M-60,-22Q0,-6 60,-22M-30,-34v20M20,-32v20M-6,-14v18M40,-16v16', w=2.2), s=s)
def rope(x1, y1, x2, y2, sag=20): return path(f'M{x1},{y1}Q{(x1+x2)/2},{(y1+y2)/2+2*sag} {x2},{y2}', w=2.6)
def cloth(x, y, w, h, c, stripe=False): return path(f'M{x},{y}h{w}v{h}q{-w/4},8 {-w/2},0t{-w/2},0Z', c, 2.6) + (path(f'M{x+4},{y+h*.7}h{w-8}M{x+4},{y+h*.82}h{w-8}', w=2.4, ink=GOLD) if stripe else '')
def spin(x, y, r=16): return path(f'M{x-r},{y}q{r},{-r*.7} {2*r},0', w=2.4) + path(f'M{x-r*.6},{y+8}q{r*.6},{-r*.4} {1.2*r},0', w=2.4)
def zzz(x, y, s=1, c=INK): return at(x, y, path('M0,0h12l-12,14h12M18,-18h9l-9,10h9', w=2.6, ink=c), s=s)
def ice(x, y, s=1): return at(x, y, poly((-8, 0), (8, 0), (0, 24), fill=SAND, w=2.4), oval(0, -6, 10, 10, ROSE, 2.4), s=s)
def splash(x, y, s=1): return at(x, y, path('M-26,0q-8,-16 -20,-18M-10,-4q-2,-20 -10,-28M10,-4q2,-20 10,-28M26,0q8,-16 20,-18', w=4, ink='#5E94B0'), s=s)
def puddle(x, y, rx=60, ry=13): return oval(x, y, rx, ry, WATER, 2.4)
def sofa(x, y, w=200, c=PLUM): return box(x + 8, y - 104, w - 16, 70, c, 12) + box(x + 6, y - 58, w - 12, 40, c, 6) + box(x - 8, y - 72, 26, 60, c, 10) + box(x + w - 18, y - 72, 26, 60, c, 10) + ''.join(box(a, y - 12, 9, 12, DARKWOOD) for a in (x + 6, x + w - 15))

PICTURES = {}
def picture(name, *parts): PICTURES[name] = ''.join(parts)

# A market street. A cow stands in the road, so the bus can't pass and its driver shouts. A dog runs off with a loaf, and the baker is after it.
# Fruit on a cart, vegetables under an awning, a woman bargaining, a porter with a sack on his head, a girl pointing at balloons, a cat asleep on a roof.
picture('market',
    outside(330, SKY, SAND), houses(330), strip(400, 130),
    # The vegetable shop.
    box(30, 190, 230, 190, '#D9A68B'), awning(18, 176, 254), cat(200, 176, 1, .8, GREY, sleep=True), zzz(246, 126), P(DADA, 150, 376, .72, mood='happy', a=(50, 130)), crate(30, 386, 74, 40), pile(66, 340, '#C8553D', 4, 9), crate(108, 386, 74, 40), pile(144, 340, '#7FA65A', 4, 9), crate(186, 386, 74, 40), pile(222, 340, '#8B5A7C', 4, 9),
    P(WOMAN, 316, 400, .72, d=-1, mood='angry', a=(54, 150), b=(20, 80)), sack(300, 372, .6, TEAL),
    # The road.
    bus(800, 516, .95, -1, faces=0), P(GUARD, 625, 500, .72, d=-1, mood='shout', a=(60, 190), b=(-50, 150)), cow(440, 508, 1, .92),
    P(COOLIE, 236, 526, .74, 'walk', a=(16, 224), b=(-24, 218)), at(242, 356, sack(0, 0, 1)),
    # In front: the balloon man and the girl, the fruit cart, the dog and the baker.
    P(YOUTH, 60, 700, .78, mood='grin', a=(50, 160)), ''.join(balloon(98 + a, 500 + b, c, (100, 575)) for a, b, c in ((-30, 4, GOLD), (0, -26, CLAY), (32, 2, TEAL))),
    P(GIRL, 185, 704, .84, d=-1, mood='grin', a=(58, 200)), P(AMMI, 250, 700, .78, d=-1, mood='happy', a=(56, 100)),
    cart(430, 704, 210), pile(370, 600, '#E9B44C', 4, 11), pile(446, 602, '#C8553D', 4, 11), banana(506, 590, .8, 40), banana(518, 594, .8, 60), P(BABA, 560, 700, .78, d=-1, mood='grin', a=(50, 150), b=(44, 110)), P(LARKA, 330, 706, .84, mood='happy', a=(54, 122)),
    dog(830, 692, 1, .9, pose='run', mouth=roti(88, -58, .9)), P(COOK, 672, 700, .78, 'run', mood='angry', a=(70, 170), b=(40, 120)))

# A kitchen at noon. The milk boils over while Mother is on the phone. The cat has a fish and is on the shelf. A boy on a stool reaches for the sweets; the girl holds a finger to him.
# Grandmother rolls bread, Grandfather sits and reads, Father cuts onions and cries, the baby has emptied the flour over itself.
picture('kitchen',
    inside('#E6C6A8', 420), window(420, 60, 150, 110), at(495, 150, tree(0, 20, .3)),
    shelf(40, 170, 270), jar(80, 170, GOLD), jar(126, 170, CLAY), jar(172, 170, LEAF), cat(256, 170, 1, .95, mouth=fish(50, -42, .7, 1, 20)),
    shelf(660, 150, 250), pot(710, 150, .8), pot(780, 150, .9, GREY), jar(846, 150, ROSE, 1.15), jar(888, 150, ROSE, 1.15),
    # The stove, with the milk going over.
    stove(480, 420), at(480, 370, path('M-34,-44H34V0H-34Z', SILVER), path('M-40,-44Q-30,-66 -14,-54Q0,-72 16,-54Q34,-66 40,-44Q46,-20 36,2Q30,-20 26,-34H-26Q-34,-10 -42,6Q-46,-20 -40,-44Z', WHITE)),
    P(AMMI, 370, 470, .86, d=-1, mood='grin', a=(-4, 186), b=(50, 130)), phone(374, 306, 1.1),
    # The boy on the stool, and his sister.
    box(735, 322, 70, 12, WOOD), line((745, 334), (737, 450), w=7), line((795, 334), (803, 450), w=7), P(BOY, 768, 322, .84, mood='grin', a=(66, 205), b=(56, 214)), P(LADKI, 676, 460, .84, mood='oh', a=(60, 210), b=(16, 160)),
    # Father cries over the onions.
    table(560, 640, 200, 100), P(ABBU, 520, 640, .86, mood='cry', a=(62, 134), b=(56, 126)), pile(690, 520, '#C98F9A', 3, 13, 2), oval(610, 526, 15, 8, '#EBD5DD', 2.4), oval(640, 526, 10, 6, '#EBD5DD', 2.4), line((582, 512), (606, 526), w=5),
    # Grandfather, Grandmother and the baby.
    chair(890, 660, 1.05, -1), P(DADA, 886, 660, .84, 'sit', d=-1, mood='calm', a=(60, 124), b=(52, 112), more='glasses'), book(834, 562, TEAL, 1.2),
    mat(60, 610, 290), P(DADI, 130, 660, .86, 'floor', mood='happy', a=(74, 34), b=(56, 34)), oval(206, 634, 34, 9, WOOD), roti(206, 628, .9), line((180, 620), (234, 618), w=9), line((184, 620), (230, 618), ink=SAND, w=5), plate(290, 640, 28, None), roti(290, 634, .8), roti(290, 626, .8),
    at(400, 690, path('M-40,-44H24V0H-40Z', '#C99A5B'), s=1), path('M424,660Q470,640 500,690H380Z', WHITE, 2.6), P(BABY, 470, 694, .6, 'floor', mood='grin', a=(40, 110), b=(-34, 106)), dot(462, 604, 9, 5, WHITE), dot(490, 640, 8, 6, WHITE), dot(446, 650, 7, 5, WHITE))

# The yard of a house in the morning. A goat eats a shirt off the line, and the woman who hung it runs at it. Grandfather sleeps on the cot in all the noise.
# A boy is up the tree for a mango and can't get down, his ladder lying below. Hens and chicks, a girl skipping, a woman sweeping, a man washing at the tap, a cat stalking a bird.
picture('yard',
    outside(330, SKY, SAND), sun(890, 70, 30), box(-10, 120, 330, 230, '#E2B98A'), box(-20, 96, 350, 28, CLAY), door(60, 350, 90, 180), window(200, 190, 80, 70), box(320, 250, 660, 90, '#D9A68B'),
    tree(560, 470, 1.35), mango(470, 250), mango(520, 200), mango(650, 220), P(BOY, 600, 300, .84, 'sit', seat=40, mood='oh', a=(-6, 170), b=(60, 60)), at(500, 505, line((-80, 0), (80, -14), w=6), line((-76, -26), (84, -40), w=6), ''.join(line((a, -a * .09 - 7), (a + 4, -a * .09 - 32), w=5) for a in (-60, -30, 0, 30, 60))),
    # The line of washing.
    rope(30, 250, 440, 240, 10), line((440, 230), (440, 420), w=7), cloth(330, 254, 60, 80, PLUM, True), shirt(180, 300, .5, TEAL, stripe=False), cloth(236, 260, 74, 66, GOLD), goat(100, 440, 1, 1.05, mouth=at(92, -64, shirt(0, 0, .5, CLAY))), P(WOMAN, 280, 450, .8, 'run', d=-1, mood='shout', a=(70, 190), b=(-30, 200)),
    # The tap.
    box(806, 250, 12, 170, GREY), path('M812,262h-34v14', w=9), path('M812,262h-34v14', w=4, ink=GREY), path('M778,280v90', w=6, ink=WATER), bucket(778, 430, 1, NAVY), P(MAN, 886, 440, .8, d=-1, lean=22, mood='happy', a=(92, 130), b=(84, 120)),
    # The cot.
    zzz(330, 480, 1.3), cot(60, 620, 270), lie(BABA, 180, 556, .95, MINT), hen(430, 700, -1, 1.1), chick(476, 700), chick(506, 690), chick(490, 716, -1),
    P(DIDI, 690, 610, .84, d=-1, lean=16, mood='calm', a=(50, 96), b=(44, 116)), at(80, -30, path('M562,560L520,640', w=6), path('M524,630L488,656L512,668L536,640Z', GOLD, 2.6), dot(476, 664, 4, 3, WOOD), dot(462, 654, 4, 3, WOOD)),
    at(76, 0, P(GIRL, 800, 640, .9, 'jump', mood='grin', a=(54, 110), b=(-54, 110)), path('M764,564Q700,430 800,450Q900,430 838,564', w=3.4, ink=CLAY)), pot(910, 700, 1.1), cat(700, 706, 1, .8, GREY), bird(800, 706, 1, .8))

# A station. The train is leaving, and a man runs after it with his case while his wife holds out a hand from the door. A monkey takes a banana from a sleeping man's bag.
# A porter with three cases on his head, a tea seller, a family saying goodbye, a child crying, a dog asleep, a woman looking at the clock.
picture('station',
    flat(0, 0, W, H, SKY), flat(0, 300, W, 60, '#8E8A7E'), line((-5, 346), (W + 5, 346), w=6), coach(-60, 344, 480, NAVY, (1, 3, 5)), coach(440, 344, 560, NAVY, (0, 2, 5)), P(WOMAN, 392, 318, .62, mood='shout', a=(66, 170), b=(-20, 150)),
    flat(0, 360, W, H, STONE), line((-5, 360), (W + 5, 360)), box(-10, 40, W + 20, 34, CLAY), *[box(x, 74, 16, 330, TEAL) for x in (40, 900)],
    line((700, 74), (700, 100), w=5), oval(700, 130, 30, fill=WHITE, w=4), line((700, 130), (700, 112), w=3.4), line((700, 130), (714, 138), w=3.4),
    P(MAN, 530, 450, .8, 'run', d=-1, mood='shout', a=(66, 190), b=(-44, 100)), bag(570, 432, .7),
    P(COOLIE, 160, 480, .84, 'walk', mood='calm', a=(30, 226), b=(-36, 222)), at(166, 282, bag(0, 0, 1, PLUM), at(0, -52, bag(0, 0, .85, TEAL)), at(2, -96, bag(0, 0, .6, GOLD))),
    P(NANI, 740, 470, .8, mood='worry', a=(-2, 60), b=(20, 210)), bag(790, 474, .8, TEAL),
    # Saying goodbye.
    P(DADI, 850, 520, .8, mood='cry', a=(46, 150)), P(YOUTH, 916, 520, .8, d=-1, mood='sad', a=(50, 150), b=(40, 130)), 
    # The tea seller.
    P(POST, 330, 660, .86, mood='shout', a=(52, 120), b=(-26, 90)), kettle(300, 610, .9), tray(388, 556, 3), P(DIDI, 470, 664, .84, d=-1, mood='happy', a=(56, 140)), 
    # The sleeper and the monkey.
    bench(590, 640, 300), P(BABA, 670, 640, .84, 'sit', seat=70, mood='sleep', nod=14), zzz(610, 470, 1.2), bag(790, 584, .95, GOLD), monkey(880, 582, -1, .84, a=(56, -60)), banana(832, 520, .9, 20),
    P(LARKA, 200, 690, .9, mood='cry', b=(20, 150)), ice(238, 692, 1.1), dog(80, 690, 1, .9, pose='sleep'))

# A park. The dog has the ball and the cricketers are after it. A kite is stuck in the tree. An old man pushes a child on a swing, two old friends laugh on a bench,
# a girl's ice cream has fallen and she cries, a man asleep under a newspaper, a woman running, ducks on a pond.
picture('park',
    outside(280, SKY, GRASS), cloud(150, 70), cloud(480, 50, .8), sun(840, 66, 28), *[bush(x, 290, 1.1) for x in (330, 440, 900)], path('M-10,470Q300,400 520,470T970,450V520Q760,540 520,540T-10,540Z', SAND),
    tree(120, 440, 1.25), kite(80, 190, .95, 30), P(LADKI, 230, 440, .84, d=-1, mood='oh', a=(56, 230), b=(-10, 90)),
    # The swing.
    path('M520,400L560,170H740L780,400M560,170L590,400M740,170L710,400', w=8, ink=CLAY), line((626, 174), (606, 330), w=3), line((672, 174), (656, 332), w=3), box(596, 328, 66, 9, WOOD, line=2.6), P(LARKA, 628, 384, .84, 'sit', seat=74, mood='grin', a=(16, 160), b=(-14, 160)), P(DADA, 520, 420, .8, mood='grin', a=(64, 130), b=(58, 120)),
    # The pond.
    oval(860, 390, 120, 40, WATER), ripples((800, 380), (880, 410)), *[at(x, y, path('M-22,-6Q-10,8 12,4Q24,0 20,-14Q24,-28 14,-30Q4,-30 6,-14Q-8,-10 -22,-6Z', WHITE, 2.4), poly((21, -24), (31, -21), (21, -18), fill=GOLD, w=2), dot(15, -24, 1.8)) for x, y in ((830, 384), (890, 392))],
    P(DIDI, 420, 520, .8, 'run', mood='calm', a=(50, 130), b=(-34, 110)),
    # The bench.
    bench(690, 560, 230), P(BABA, 750, 560, .8, 'sit', mood='grin', b=(40, 150)), P(ABBU, 860, 560, .8, 'sit', d=-1, mood='grin', a=(-10, 80)),
    # Cricket.
    stumps(60, 640), P(BOY, 130, 640, .9, mood='oh', a=(-40, 100), b=(-36, 96)), bat(88, 584, 20, .9), P(YOUTH, 300, 650, .84, 'run', mood='shout', a=(74, 170), b=(-30, 150)), P(LARKA, 210, 690, .9, 'run', mood='shout', a=(66, 180), b=(-40, 130)), dog(440, 680, 1, 1, pose='run', mouth=ball(84, -62, 11)),
    P(GIRL, 570, 670, .92, mood='cry', a=(30, 130), b=(-24, 130)), at(610, 690, ice(0, 0, 1.3), turn=170), path('M590,694q20,-10 46,0q-10,8 -46,0Z', ROSE, 2.2),
    lie(MAN, 755, 676, .85, MINT), at(884, 662, path('M-32,-26L0,-34L32,-26V22L0,14L-32,22Z', WHITE, 2.6), path('M0,-34V14M-24,-16l16,-4M-24,-4l16,-4M-24,8l16,-4M8,-20l16,4M8,-8l16,4M8,4l16,4', w=1.8)))

# A classroom. The teacher draws a tree on the board and hasn't seen: a boy asleep, a paper aeroplane, a boy feeding a crow at the window. One girl puts up her hand, another has upset her water over a book.
# Someone comes in late, out of breath. A cat is under a desk.
picture('school',
    inside('#D9D5B8', 400, '#D8B98A'), box(300, 60, 330, 200, WOOD, 4), box(312, 72, 306, 176, '#2F5B4F', 2), path('M460,220v-60M460,190l-30,-24M460,180l28,-24', w=6, ink=CREAM), oval(460, 128, 56, 36, ink=CREAM, w=5), dot(440, 122, 6, fill=CLAY), dot(474, 134, 6, fill=CLAY),
    P(DOCTOR, 560, 420, .84, d=-1, back=True, a=(68, 214)), 
    window(60, 80, 170, 130, bars=False), crow(140, 206, 1, .9), box(56, 380, 60, 50, WOOD, 3), P(BOY, 86, 382, .9, mood='grin', b=(50, 204)), roti(126, 238, .4),
    door(800, 400, 110, 260, open=True, inside=SKY), P(LARKA, 830, 440, .9, 'run', d=-1, mood='worry', a=(50, 150), b=(-30, 130)), bag(872, 376, .55), path('M760,300q-14,10 -8,22M744,318q-12,8 -8,20', w=2.6, ink='#5E94B0'),
    plane(690, 190, 1.4, -14), path('M600,240Q640,220 660,204', w=2.2, ink=GREY, more='stroke-dasharray="6 8"'),
    # The desks.
    P(LADKI, 130, 600, .92, 'sit', seat=74, mood='grin', b=(-16, 196), a=(40, 100)), P(BOY, 290, 600, .92, 'sit', seat=74, mood='sleep', nod=34, lean=22, a=(70, 100), b=(66, 96)), zzz(330, 430, 1.2), table(70, 610, 330, 76), book(150, 524, CLAY, 1), 
    P(GIRL, 560, 600, .92, 'sit', seat=74, mood='oh', a=(56, 160), b=(-20, 160)), P(LARKA, 720, 600, .92, 'sit', d=-1, seat=74, mood='grin', a=(60, 104), b=(50, 100)), table(500, 610, 330, 76), book(700, 524, TEAL, 1), at(640, 520, cup(0, 0, .8, False), turn=90), path('M596,522q-24,-8 -40,4q30,8 50,2Z', WATER, 2.2), path('M590,540v30M574,538v18', w=5, ink=WATER), book(566, 526, GOLD, .9),
    cat(300, 690, 1, .9, '#D98E4A'), bag(120, 700, .9, CLAY), bag(640, 704, .9, TEAL), book(700, 706, PLUM, 1), line((740, 706), (790, 694), w=5), ball(860, 690, 14))

# A wedding. The bride and groom sit on the stage and try not to laugh: Uncle is asleep in his chair with a plate on his knees. A boy under the table eats all the sweets.
# Drummers, dancers, a photographer, Grandmother wiping her eyes, a goat in at the side eating the garland, a cook carrying in a big dish.
picture('wedding',
    inside('#E8B9A0', 420, '#D9936F'), flags(20, 40), ''.join(dot(x, 150 + (x % 80) * .2, 7, fill=GOLD) for x in range(300, 670, 24)),
    box(300, 330, 370, 100, PLUM, 4), sofa(380, 350, 210, GOLD), P(BRIDE, 440, 376, .8, 'sit', mood='grin', b=(30, 80)), P(GROOM, 535, 376, .8, 'sit', d=-1, mood='grin', b=(30, 80)), ''.join(dot(a, b, 5, fill=GOLD) for a, b in ((516, 262), (518, 276), (524, 288), (533, 296), (543, 290), (549, 278), (552, 264))),
    P(DADI, 330, 440, .8, d=1, mood='cry', a=(20, 186), more=''), cloth(334, 296, 20, 22, WHITE),
    # The food.
    P(COOK, 890, 440, .84, 'walk', d=-1, mood='happy', a=(66, 130), b=(58, 124)), oval(824, 326, 46, 10, SILVER), path('M788,322q36,-46 72,0Z', GOLD, 2.6),
    box(690, 506, 240, 134, '#8A4F3E', 3), P(BOY, 780, 638, .9, 'floor', mood='grin', b=(56, 100), a=(60, 40)), oval(860, 630, 24, 7, SILVER, 2.4), pile(860, 621, GOLD, 4, 7, 3), path('M680,500H940V528Q908,540 875,528T810,528T745,528T680,528Z', WHITE, 2.8), plate(740, 496, 30, CLAY), plate(810, 496, 30, GOLD), plate(884, 496, 30, None),
    # Uncle.
    chair(610, 650, 1.05), P(ABBU, 610, 650, .84, 'sit', mood='sleep', nod=20, a=(40, 70), b=(30, 70)), plate(650, 584, 26, GOLD), zzz(664, 440, 1.2),
    # The drummers and dancers.
    P(BABA, 90, 480, .84, mood='grin', a=(64, 110), b=(-34, 110)), drum(100, 390, .8), notes(180, 270), notes(40, 230, .8), P(DIDI, 226, 660, .88, 'jump', mood='grin', a=(56, 220), b=(-56, 220)), P(YOUTH, 370, 680, .88, 'jump', d=-1, mood='grin', a=(56, 220), b=(-56, 200)), P(GIRL, 480, 690, .9, 'jump', mood='grin', a=(50, 220), b=(-50, 220)),
    goat(70, 690, 1, 1, mouth=''.join(dot(86 + a, -64 + b, 6, fill=GOLD) for a, b in ((0, 0), (6, 10), (8, 22), (6, 34), (-2, 44)))),
    P(MAN, 240, 440, .8, mood='happy', a=(46, 180), b=(40, 170)), box(272, 294, 30, 22, INK, 3), oval(300, 305, 7, fill=SKY, w=2.4))

# A clinic. A boy hides under the bench, because the doctor has the needle ready. A man's foot is in a big bandage.
# A baby being weighed, a woman sneezing so that papers fly, a nurse with medicine, an old man who can't hear, and the shelves are full of bottles.
picture('clinic',
    inside('#CFE0D8', 420, '#D9D5C8'), box(40, 90, 230, 200, WHITE, 4), *[line((40, y), (270, y)) for y in (156, 222)], *[bottle(64 + i * 30, 156, c, .95) for i, c in enumerate((TEAL, CLAY, GOLD, PLUM, TEAL, LEAF, CLAY))], *[bottle(64 + i * 30, 222, c, .95) for i, c in enumerate((GOLD, GOLD, CLAY, TEAL, PLUM, CLAY))], *[bottle(94 + i * 40, 288, c, .95) for i, c in enumerate((LEAF, CLAY, TEAL, GOLD))],
    P(POST, 150, 410, .82, back=True, a=(40, 206), b=(-40, 70)), box(40, 330, 250, 100, TEAL, 3), P(NANI, 330, 440, .8, d=-1, mood='happy', a=(60, 130)), bottle(280, 334, CLAY, .9), 
    # The doctor and her needle.
    box(720, 90, 90, 70, WHITE, 4), path('M765,104v42M744,125h42', w=12, ink=CLAY), P(DOCTOR, 640, 470, .88, mood='happy', a=(56, 180), b=(40, 100)), at(692, 306, box(-8, -30, 16, 36, SKY, 2, line=2.4), line((0, -30), (0, -52), w=2.6), line((0, 6), (0, 16), w=4), line((-8, 16), (8, 16), w=4), turn=20), P(LADKI, 740, 470, .88, d=-1, mood='cry', a=(-10, 120), b=(10, 160)), P(WOMAN, 816, 470, .84, d=-1, mood='worry', a=(50, 100)),
    # The baby on the scales.
    box(420, 350, 110, 90, WOOD, 3), box(440, 320, 70, 32, SILVER, 4), oval(475, 336, 10, fill=WHITE, w=2.2), oval(475, 316, 48, 8, SILVER), P(BABY, 475, 318, .5, 'floor', mood='grin', a=(44, 120), b=(-30, 50)), P(MAN, 560, 450, .8, d=-1, mood='grin', a=(56, 170)),
    # The bench, and who is under it.
    P(BOY, 280, 676, .9, 'squat', lean=30, mood='worry', a=(60, 20), b=(40, 20)), box(60, 560, 470, 16, WOOD, 3), box(80, 576, 14, 90, DARKWOOD), box(496, 576, 14, 90, DARKWOOD),
    P(YOUTH, 130, 654, .86, 'sit', seat=94, mood='sad', feet=((60, 20), (100, 54))), at(222, 604, path('M-26,-22Q24,-30 34,-8Q38,18 14,22Q-20,26 -30,12Z', WHITE), path('M-14,-22l8,44M4,-24l8,46', w=2.2)), box(196, 624, 60, 40, CLAY, 4),
    P(DIDI, 440, 654, .86, 'sit', d=1, seat=94, lean=16, mood='shout', a=(30, 166)), path('M508,470l22,-8M510,484h24M506,498l20,8', w=3.4), *[at(x, y, box(-16, -11, 32, 22, WHITE, 2, line=2.2), line((-9, -3), (9, -3), w=1.6), line((-9, 4), (9, 4), w=1.6), turn=t) for x, y, t in ((570, 480, -20), (630, 500, 24), (580, 540, 50), (640, 560, -30))],
    # The old man and the nurse.
    chair(880, 680, 1.1, -1), P(BABA, 880, 680, .86, 'sit', d=-1, mood='oh', a=(-6, 206), b=(20, 80)), P(AMMI, 740, 690, .86, mood='shout', a=(40, 200), b=(56, 130)), bottle(792, 582, GOLD, 1))

# A river. A boy's fishing line has caught a shoe. A man has fallen in from the boat, which is too full, and his hat floats off. Women wash clothes and one shirt is carried away.
# A buffalo that won't come out though its owner pulls, a boat with a sail, a heron with a fish, a man washing his cycle.
picture('river',
    outside(220, SKY, GRASS), sun(120, 70, 28), hut(840, 230, .7), hut(700, 226, .55, '#D9A68B'), tree(560, 236, .7), flat(0, 270, W, 270, WATER), line((-5, 270), (W + 5, 270)), ripples((40, 330), (300, 310), (520, 480), (880, 330), (620, 300), (200, 500), (380, 380)),
    # The sail, far off, and the boat that is too full.
    path('M262,280L262,150Q180,200 176,262L262,262Z', CREAM), boat(280, 300, 130), P(BABA, 290, 290, .42, 'floor', mood='happy'),
    P(DADA, 440, 410, .7, 'sit', seat=30, mood='oh', a=(60, 130)), P(AMMI, 500, 408, .7, 'sit', seat=30, mood='shout', a=(66, 130)), P(YOUTH, 380, 408, .7, 'sit', seat=30, mood='oh'), goat(556, 398, 1, .6), boat(470, 420, 280), ripples((340, 440), (560, 440)),
    P(MAN, 670, 520, .8, mood='shout', a=(40, 240), b=(-50, 230)), path('M600,424H740V520H600Z', WATER, 0, WATER), splash(672, 424, 1.3), ripples((620, 446), (680, 456)), at(800, 350, path('M-30,0q0,-34 30,-34t30,34Z', GOLD), path('M-44,0Q0,12 44,0', w=6), s=.66), ripples((770, 366),), 
    # The buffalo and its owner.
    buffalo(860, 486, -1, 1), ripples((770, 494), (880, 500)), path('M752,446Q720,480 668,536', w=3.4),
    # The bank.
    path('M-10,520Q200,560 460,540T970,560V730H-10Z', SAND), P(ABBU, 620, 660, .84, d=1, lean=-16, mood='angry', a=(60, 150), b=(50, 140)),
    P(WOMAN, 400, 640, .84, 'squat', mood='oh', a=(62, 120), b=(30, 50)), P(DIDI, 270, 640, .84, 'squat', mood='grin', a=(60, 40), b=(50, 60)), box(310, 612, 50, 24, STONE, 8), cloth(312, 598, 40, 26, PLUM), bucket(180, 670, .9, CLAY), shirt(500, 480, .5, CLAY, stripe=False), ripples((474, 512),),
    # The angler with his shoe.
    P(BOY, 46, 620, .92, mood='oh', a=(50, 130), b=(44, 116)), line((82, 540), (166, 410), w=5), line((166, 410), (166, 458), w=2), slipper(170, 472, .9, 1, CLAY, 70), 
    cycle(810, 690, .9), P(LARKA, 900, 690, .92, d=-1, mood='grin', a=(56, 100), b=(40, 70)), bucket(730, 706, .8, NAVY), at(510, 700, line((-4, 0), (-4, -34), w=3), line((6, 0), (6, -34), w=3), path('M-26,-40Q0,-66 24,-46Q22,-26 0,-32Q-14,-30 -26,-40Z', WHITE), path('M20,-50Q40,-70 24,-96', w=9), path('M20,-50Q40,-70 24,-96', w=5, ink=WHITE), oval(26, -100, 9, 8, WHITE, 2.4), dot(29, -102, 1.8), poly((34, -102), (56, -96), (34, -96), fill=GOLD, w=2), fish(62, -92, .5, 1, 60)))

# A village. The tractor is stuck in the mud and four people push while the driver looks at his phone.
# A goat on the roof, a woman milking a cow, girls at the well with one pot broken, a man asleep in the field while birds eat the grain.
picture('village',
    outside(260, '#D7E6E4', GRASS), sun(480, 66, 28), path('M-10,260Q160,180 340,260T720,250T970,260Z', '#93B06A'), hut(150, 330, 1.05), goat(150, 150, 1, .75), P(DADI, 50, 420, .8, mood='shout', a=(40, 220), b=(-20, 90)),
    tree(880, 350, 1), 
    # The well.
    well(730, 360, 1), P(LADKI, 820, 400, .92, d=-1, mood='cry', a=(10, 120), b=(20, 160)), at(30, 0, path('M780,420l20,-20l10,16l18,-14l6,24q-30,12 -54,-6Z', '#B7743F', 2.6), path('M760,430q40,-12 90,0q-40,12 -90,0Z', WATER, 2.2)), P(DIDI, 640, 400, .84, mood='happy', a=(20, 216), b=(-40, 90)), pot(646, 216, .9),
    # Milking.
    cow(440, 420, 1, .95), P(AMMI, 380, 440, .82, 'squat', mood='grin', a=(56, 60), b=(50, 54)), bucket(438, 440, .6, SILVER), cat(520, 446, -1, .55, GREY),
    # The grain and the sleeper.
    path('M-10,520H270V640H-10Z', '#D9B968', 2.6), *[path(f'M{x},{y}q-4,-16 0,-26M{x},{y-12}l8,-8M{x},{y-12}l-8,-8', w=2.4, ink='#9A7B2E') for x in range(16, 260, 34) for y in (548, 590, 632)], bird(70, 560, 1, .9), bird(130, 600, -1, .9), bird(190, 552, 1, .9), crow(238, 602, -1, .7), lie(BABA, 130, 680, .84, CREAM),
    # The tractor in the mud.
    path('M440,640Q560,600 700,624T940,650Q900,712 700,708T440,640Z', '#8A6542', 2.8), at(760, 672, box(-40, -92, 130, 50, CLAY, 6), box(-80, -110, 60, 70, CLAY, 6), box(60, -130, 9, 40, INK), oval(-48, -34, 46, fill='#3B3533'), oval(-48, -34, 20, fill=GOLD), oval(74, -22, 28, fill='#3B3533'), oval(74, -22, 12, fill=GOLD)), smoke(832, 540, .5), P(YOUTH, 706, 640, .74, 'sit', seat=74, mood='grin', a=(40, 150), b=(34, 130)), phone(738, 528, 1),
    P(MAN, 590, 660, .84, 'walk', lean=20, mood='angry', a=(74, 120), b=(70, 100)), P(ABBU, 490, 670, .84, 'walk', lean=22, mood='worry', a=(82, 130), b=(78, 110)), P(LARKA, 400, 680, .92, 'walk', lean=20, mood='grin', a=(74, 130), b=(66, 110)), 
    P(GIRL, 262, 440, .84, d=-1, mood='grin', b=(56, 204)), hen(330, 560, 1, .9), chick(370, 560))

# Rain in a street. Everyone is under one shop's awning but a boy who dances in a puddle and an old man who holds his umbrella over a goat. A car splashes a man in white.
# Paper boats, a woman with her basket on her head, a broken umbrella, a shopkeeper pleased with his sales of umbrellas, a cat in a window, a frog.
picture('rain',
    outside(320, '#B9C7CC', '#B7B0A4'), houses(320), cloud(120, 50, 1.3, '#8D9499'), cloud(420, 40, 1.5, '#8D9499'), cloud(760, 50, 1.4, '#8D9499'), box(30, 170, 420, 210, '#E2B98A'), window(330, 220, 90, 80, '#F6DFA0', False), cat(376, 300, -1, .8), box(60, 220, 230, 160, '#5B4636'), 
    P(DADA, 120, 400, .76, mood='grin', a=(40, 170)), at(196, 300, umbrella(0, 0, .5, TEAL)), at(250, 300, umbrella(0, 0, .5, CLAY)), box(60, 330, 230, 56, WOOD, 3), awning(10, 156, 470, 50, TEAL, CREAM),
    P(WOMAN, 330, 420, .8, mood='worry', b=(40, 90)), P(ABBU, 400, 426, .8, mood='calm', a=(10, 90)), P(LADKI, 270, 430, .9, mood='grin', a=(50, 180)), P(POST, 210, 430, .8, d=1, mood='worry'), P(DIDI, 40, 430, .8, mood='happy', a=(50, 90)), drops(110),
    strip(470, 110, '#8F8B86'),
    car(720, 560, 1.15, -1, CLAY), splash(870, 556, 1.7), splash(836, 560, 1.2), P(dict(MAN, top=WHITE, legs=WHITE), 910, 470, .8, d=-1, mood='shout', a=(40, 200), b=(-20, 200)), dot(890, 370, 6, 5, '#8A6542'), dot(918, 390, 7, 6, '#8A6542'), dot(904, 420, 6, 5, '#8A6542'), dot(898, 440, 5, 5, '#8A6542'),
    P(YOUTH, 600, 460, .8, 'run', d=-1, mood='shout', a=(30, 220), b=(-30, 130)), at(576, 330, line((0, 0), (0, -50), w=5), path('M-60,-96Q-40,-60 0,-50Q40,-60 60,-96Q30,-90 20,-74Q0,-86 -20,-74Q-30,-90 -60,-96Z', NAVY)),
    # In front.
    P(BABA, 170, 690, .88, mood='grin', b=(66, 114)), umbrella(228, 592, 1.2, CLAY), goat(270, 696, 1, .95),
    puddle(500, 680, 110, 22), P(BOY, 500, 672, .94, 'jump', mood='grin', a=(56, 220), b=(-56, 220)), splash(500, 676, 1.4),
    puddle(800, 680, 130, 20), *[at(x, y, poly((-24, -8), (24, -8), (14, 6), (-14, 6), fill=WHITE, w=2.4), poly((-12, -8), (0, -28), (12, -8), fill=WHITE, w=2.4)) for x, y in ((770, 674), (850, 680))], P(GIRL, 670, 690, .92, 'squat', mood='grin', a=(76, 20), b=(50, 60)), at(390, 690, path('M-16,0Q-20,-18 0,-18Q20,-18 16,0Z', LEAF, 2.4), oval(-7, -20, 5, 5, WHITE, 2), oval(7, -20, 5, 5, WHITE, 2), dot(-7, -20, 2), dot(7, -20, 2)), drops(46, 470, 720, .3))

# A roadside café. The waiter slips on a banana skin and the tray goes flying. A customer finds a fly in the soup. The dog waits under the table for what the boy secretly gives it.
# A cook at the tandoor, a lorry driver asleep in his cab, a man who can't pay with his empty pocket out, a woman fanning her mouth from the chillies.
picture('cafe',
    outside(340, SKY, SAND), lorry(800, 336, 1, -1), box(-10, 120, 470, 230, '#D9A68B'), awning(-10, 104, 490, 44, CLAY, GOLD), oval(686, 212, 13, fill=BROWN, w=2.2), path('M673,210q13,-22 26,0Z', BLACK, 2), path('M679,214q3,3 6,0M688,214q3,3 6,0', w=1.8), zzz(630, 120, 1.2),
    P(COOK, 90, 380, .82, mood='happy', a=(56, 150), b=(50, 110)), path('M120,390V320Q150,300 200,320V390Z', '#B5714B'), oval(160, 316, 40, 10, '#4B2F26'), path('M146,316q-2,-18 10,-24q0,10 6,6q8,-8 6,-14q14,14 6,32Z', '#F08A3C', 2), roti(146, 258, .8), smoke(214, 260, .5),
    P(DADA, 372, 390, .8, mood='angry', a=(56, 140), b=(-10, 100)), box(230, 320, 110, 70, WOOD, 3), jar(260, 320, GOLD), jar(300, 320, CLAY), P(YOUTH, 478, 400, .8, d=-1, mood='worry', a=(-34, 90), b=(30, 80)), at(-22, 0, path('M486,318l-20,10l10,20l16,-14Z', WHITE, 2.4), path('M518,318l20,10l-8,20l-18,-14Z', WHITE, 2.4)),
    # The waiter.
    at(690, 530, P(MAN, 0, 0, .84, mood='shout', feet=((60, 40), (100, 70)), a=(70, 220), b=(-50, 200)), turn=-28), at(800, 506, path('M-4,-14L4,-14L6,-2Q22,-4 26,10Q12,2 6,6Q8,14 2,18Q-4,12 -4,6Q-14,2 -26,10Q-22,-6 -6,-2Z', GOLD, 2.4), s=1.2), at(800, 396, box(-50, -4, 100, 9, GREY, 3), turn=30), cup(740, 372, .9, False), at(846, 376, cup(0, 0, .9, False), turn=60), at(890, 420, plate(0, 0, 24, GOLD), turn=40), at(900, 366, plate(0, 0, 22, None), turn=-30), *[dot(x, y, 4, 6, '#B5714B') for x, y in ((760, 390), (822, 420), (862, 400), (786, 366))],
    # The first table: the fly in the soup, and the chillies.
    chair(70, 660, 1.1), P(ABBU, 70, 660, .86, 'sit', mood='angry', a=(70, 150), b=(60, 110)), chair(330, 660, 1.1, -1), P(DIDI, 330, 660, .86, 'sit', d=-1, mood='shout', a=(40, 190), b=(30, 200)), rays(270, 500, 16, 120, 220, 4), table(110, 670, 180, 96), oval(170, 560, 30, 10, CREAM), oval(170, 556, 24, 6, CLAY, 2), dot(174, 555, 5, 3.4), path('M172,552l-6,-6M178,552l6,-6', w=2), plate(248, 562, 26, LEAF), path('M236,552q12,-12 24,-2', w=6, ink=CLAY),
    # The second table: the boy and the dog.
    chair(600, 690, 1.05), P(BOY, 600, 690, .92, 'sit', seat=74, mood='grin', a=(84, 52), b=(40, 130)), P(NANI, 840, 690, .86, 'sit', d=-1, mood='happy', a=(56, 110), b=(40, 110), more='glasses'), dog(748, 694, -1, .72), table(676, 690, 150, 100), roti(676, 650, .5), plate(712, 578, 26, GOLD), cup(752, 580, 1), kettle(792, 580, .7),
    P(GIRL, 460, 690, .92, mood='grin', a=(20, 120), b=(56, 196)))

# A fair at night-fall. A small boy has lost his parents and a policeman bends to him; far off, they're looking the wrong way. The balloons have flown off with nobody to hold them, and the seller jumps after them.
# A big wheel, a sweet stall, a man with sugar floss stuck to his beard, a girl on her father's shoulders, a puppet show.
picture('fair',
    outside(350, '#F2D6B0', '#C7B27A'), wheel(200, 190, 130), flags(16, 30), 
    # The sweets.
    box(640, 170, 280, 200, '#E2B98A'), awning(626, 146, 308, 44, PLUM, CREAM), P(WOMAN, 770, 370, .78, mood='grin', a=(46, 140)), box(640, 320, 280, 60, WOOD, 3), pile(690, 312, GOLD, 5, 9), pile(780, 312, '#F08A3C', 5, 9), pile(870, 312, ROSE, 5, 9),
    # The balloons.
    ''.join(balloon(x, y, c, (x - 6, y + 70)) for x, y, c in ((430, 90, CLAY), (490, 60, GOLD), (540, 110, TEAL), (470, 140, PLUM), (580, 70, ROSE))), P(YOUTH, 460, 440, .84, 'jump', mood='shout', a=(30, 236), b=(-6, 236)),
    # The puppets.
    box(30, 390, 180, 130, CLAY, 4), box(48, 404, 144, 80, '#4B2F3A', 2), *[at(x, 474, path('M-14,0L0,-34L14,0Z', c, 2.4), oval(0, -40, 9, 9, TAN, 2.2), dot(-3, -41, 1.5), dot(4, -41, 1.5), line((0, -49), (0, -70), w=1.8, ink=CREAM)) for x, c in ((90, GOLD), (148, TEAL))],
    P(LADKI, 90, 650, .9, back=True, a=(30, 220)), P(LARKA, 170, 660, .9, back=True), 
    # The parents, looking the wrong way.
    P(AMMI, 860, 480, .8, mood='worry', a=(-6, 200), b=(-30, 100)), P(ABBU, 930, 490, .8, mood='shout', a=(14, 196), b=(-10, 190)) ,
    # The lost child and the policeman.
    P(GUARD, 560, 660, .9, 'squat', mood='happy', a=(76, 110), b=(40, 60)), P(BOY, 670, 670, .92, d=-1, mood='cry', a=(10, 156), b=(20, 160)),
    # Father with a girl on his shoulders, and the beard full of floss.
    P(GIRL, 330, 470, .8, 'sit', seat=30, mood='grin', a=(50, 190), feet=((40, 10), (48, 8))), P(MAN, 326, 650, .9, 'walk', mood='grin', a=(30, 180), b=(-34, 100)), P(BABA, 800, 690, .9, d=-1, mood='oh', a=(40, 160), b=(-30, 90)), oval(762, 530, 26, 24, ROSE, 2.6), line((762, 554), (766, 582), w=5), dot(782, 508, 11, 8, ROSE), dot(796, 516, 10, 8, ROSE), dot(772, 500, 7, 6, ROSE), notes(120, 360, .8), dog(450, 690, 1, .7), at(500, 684, ice(0, 0, 1.2), turn=100))

# The roofs of a town, in the evening, with kites. One boy's string is cut and he shouts; the winner dances. A kite has come down on Grandmother's pickles.
# A monkey sits on the water tank with a shirt, a woman shakes her fist at it, two neighbours pass a dish across the gap, a girl reads, pigeons, a man fixing the aerial while his son shouts whether the picture is good.
picture('roofs',
    flat(0, 0, W, H, '#F4D9A8'), oval(820, 200, 44, fill='#F08A3C'), houses(330, 1), flat(0, 324, W, 60, '#C9A98A'), 
    kite(250, 80, .8, 20), kite(560, 60, .75, -20, TEAL, CREAM), kite(400, 150, .6, 60, PLUM, GOLD), path('M400,178q20,30 -6,50t10,40', w=2), kite(690, 110, .6, 14, NAVY, ROSE), line((250, 112), (150, 330), w=2), line((560, 90), (640, 330), w=2),
    # Three roofs, nearer and nearer.
    box(-10, 440, 440, 300, '#D9A68B'), box(-14, 424, 448, 20, SAND), box(520, 440, 460, 300, '#E2B98A'), box(516, 424, 454, 20, SAND),
    P(BOY, 120, 426, .92, mood='grin', a=(36, 224), b=(20, 170)), P(LADKI, 50, 426, .9, 'jump', mood='grin', a=(50, 220), b=(-40, 220)), P(LARKA, 630, 426, .92, mood='shout', a=(20, 230), b=(-30, 220)),
    # The tank, the monkey and the shirt.
    box(800, 320, 120, 104, GREY, 8), box(790, 308, 140, 16, GREY, 4), monkey(860, 308, -1, .85, a=(50, -70)), shirt(800, 250, .5, TEAL), P(WOMAN, 720, 426, .8, mood='angry', a=(60, 200), b=(-20, 90)),
    # A dish across the gap.
    P(DIDI, 390, 426, .8, mood='grin', a=(76, 130), b=(66, 120)), P(AMMI, 560, 426, .8, d=-1, mood='grin', a=(74, 126)), plate(472, 322, 28, GOLD),
    # The aerial.
    line((270, 424), (270, 230), w=6), line((230, 250), (310, 250), w=4), line((240, 270), (300, 270), w=4), line((236, 232), (304, 232), w=4), P(MAN, 316, 426, .8, d=-1, mood='worry', a=(54, 190), b=(50, 150)),
    # The lower windows and the terrace in front.
    window(40, 480, 130, 110, '#F6DFA0', False), P(DADA, 100, 606, .62, mood='shout', a=(40, 180)), flat(-8, 594, 300, 140, '#D9A68B'), box(33, 586, 144, 14, WOOD), 
    box(250, 620, 740, 120, '#CFC6A5'), box(246, 606, 740, 18, SAND), mat(330, 640, 220, TEAL), P(DADI, 610, 690, .88, d=-1, mood='shout', a=(60, 200), b=(-20, 190)), *[jar(x, 684, c, 1.25) for x, c in ((360, CLAY), (400, GOLD), (520, LEAF))], at(456, 670, jar(0, 0, CLAY, 1.25), turn=80), kite(440, 640, .85, 70), 
    P(GIRL, 720, 700, .92, 'floor', mood='calm', a=(50, 100), b=(40, 90)), book(752, 640, CLAY, 1), cat(810, 700, 1, .85, GREY, sleep=True), *[bird(x, 604, d, .62, '#9FB0B8') for x, d in ((830, 1), (880, -1), (930, 1))])

# Moving house. The sofa won't go through the door. Grandmother sits in her armchair in the street and gives orders. A box has burst and the pots roll off; the cat looks out of a box and the owner looks for it.
# A lorry piled too high, a boy jumping on the mattress, a neighbour bringing tea.
picture('moving',
    outside(400, SKY, STONE), box(-10, 90, 380, 320, '#E2B98A'), box(-20, 66, 400, 28, CLAY), window(40, 150, 90, 90), box(200, 170, 130, 240, '#5B4636', line=5),
    # The sofa in the door.
    P(MAN, 226, 420, .8, mood='worry', a=(40, 110), b=(30, 90)), at(320, 410, sofa(-60, 0, 190, TEAL), turn=-12), P(YOUTH, 510, 430, .84, d=-1, lean=16, mood='angry', a=(74, 110), b=(66, 90)), rays(330, 190, 24, 200, 340, 4),
    # The lorry.
    lorry(740, 430, 1.15, 1, TEAL), at(640, 280, table(-70, 0, 140, 60), at(0, -70, chair(0, 0, .7)), at(-40, -70, bucket(0, 0, .6, CLAY)), at(46, -70, bag(0, 0, .7, PLUM))),
    # The mattress.
    at(-90, -30, box(730, 560, 200, 34, WHITE, 10), path('M750,564v26M790,564v26M830,564v26M870,564v26M910,564v26', w=2, ink=CLAY)), P(BOY, 740, 512, .92, 'jump', mood='grin', a=(56, 220), b=(-56, 220)),
    # Grandmother and her orders.
    sofa(60, 660, 150, PLUM), P(DADI, 130, 660, .9, 'sit', mood='angry', a=(74, 170), b=(30, 90)), P(NANI, 270, 640, .86, d=-1, mood='grin', a=(56, 124)), tray(214, 532, 2, 70),
    # The burst box.
    P(DIDI, 400, 640, .86, mood='oh', a=(56, 150), b=(-10, 190)), box(420, 590, 100, 60, '#C99A5B', 2), poly((520, 590), (556, 610), (544, 640), (520, 650), fill='#C99A5B'), pot(560, 680, .8), pot(620, 694, .7, GREY), at(500, 690, pot(0, 0, .75, CLAY), turn=70), plate(440, 690, 24, None), 
    # The cat, and the girl who is looking for it.
    cat(700, 660, -1, .8), box(660, 640, 84, 60, '#C99A5B', 2), P(GIRL, 870, 700, .94, mood='cry', a=(40, 180), b=(-30, 120)), box(336, 690, 40, 26, CLAY, 3), tuft(356, 692, 1.1))

# A street of trades. The barber has shaved a stripe through his customer's hair, since he was watching the cricket on television. The tailor has sewn his own sleeve to a shirt.
# A cobbler with one shoe too many, a cycle mender with a boy whose wheel is like an eight, a potter whose pot a hen sits on, a painter whose ladder a goat has under its horns.
picture('trades',
    outside(360, SKY, SAND), 
    box(-10, 90, 320, 280, '#D9A68B'), awning(-10, 76, 330, 40, NAVY, CREAM), box(330, 90, 290, 280, '#CFC6A5'), awning(322, 76, 306, 40, CLAY, CREAM), box(640, 90, 330, 280, '#E2B98A'), box(630, 70, 350, 30, TEAL),
    # The barber.
    box(20, 136, 84, 60, INK, 5), flat(28, 144, 68, 44, SKY), P(BOY, 62, 186, .2, mood='grin'), box(120, 140, 70, 90, SKY, 4), chair(210, 400, 1.15), P(YOUTH, 210, 400, .84, 'sit', mood='shout', a=(40, 170), b=(20, 70)), flat(204, 233, 12, 24, TAN), path('M186,304Q210,280 236,304L250,372H176Z', WHITE), P(DADA, 120, 410, .84, d=-1, mood='grin', a=(-6, 190), b=(-64, 196)), 
    # The tailor.
    cloth(350, 140, 50, 90, PLUM, True), shirt(450, 180, .55, GOLD, stripe=False), cloth(540, 140, 60, 80, TEAL, True), SEW(440, 330), P(ABBU, 560, 410, .84, 'sit', d=-1, seat=66, mood='oh', a=(76, 130), b=(60, 150), more='glasses'), shirt(486, 306, .4, CLAY, stripe=False),
    # The painter and the goat.
    flat(660, 130, 130, 120, MINT), path('M660,130h130v80q-14,24 -26,0t-26,14t-26,-6t-26,8t-26,-10Z', MINT, 0, MINT), line((800, 410), (840, 110), w=6), line((850, 410), (876, 110), w=6), *[line((806 + i * 6.6, 380 - i * 48), (853 + i * 4.2, 380 - i * 48), w=5) for i in range(6)], P(MAN, 846, 290, .8, d=-1, mood='shout', a=(66, 180), b=(-20, 200), feet=((-6, 0), (8, 0))), line((800, 160), (776, 176), w=8), goat(916, 446, -1, .95), at(740, 330, bucket(0, 0, .7, MINT), turn=120), splash(730, 356, .8),
    # In front: the cobbler, the cycle mender, the potter.
    mat(30, 610, 190), P(BABA, 90, 660, .88, 'floor', mood='calm', a=(70, 80), b=(60, 60), more='glasses'), slipper(150, 596, .9, 1, CLAY), slipper(200, 650, .9), slipper(160, 660, .9, -1, TEAL), P(WOMAN, 270, 650, .86, d=-1, mood='angry', a=(56, 110), b=(-20, 110), more='bare'), 
    cycle(500, 650, .95), at(444, 618, oval(0, 0, 34, 34, SAND, 0, SAND), path('M0,0Q-34,-30 -8,-40Q20,-34 0,0Q-22,34 4,40Q34,30 0,0Z', w=6)), P(LARKA, 380, 660, .92, mood='sad', a=(56, 130)), P(COOK, 590, 660, .86, 'squat', d=-1, mood='grin', a=(56, 70), b=(40, 60)),
    oval(760, 660, 46, 14, GREY), pot(760, 656, 1.05), P(AMMI, 690, 670, .88, 'floor', mood='happy', a=(60, 60), b=(48, 40)), *[pot(x, y, .9) for x, y in ((850, 690), (910, 690))], pot(880, 640, .9) , hen(882, 604, -1, 1))
