"""The pictures of the "Listen and point" sets on wanting, being able, having to, reasons, conditions, what comes first, not having, and "the one who" (structured_input.txt).
Each comes with others that differ from it in one thing only, so that it takes the small words to choose. draw.py writes them into art.txt with the rest."""
from shapes import *
from packs import body, tree, SIT, stool

GRASS = (LEAF, box(0, 66, 120, 14)); GROUND = (SAND, box(0, 66, 120, 14)); WATER = '5FA0B8'
ONE_OUT = (((-9, -34), (-9, -25)), ((12, -32), (20, -31)))
BOTH_OUT = (((-12, -32), (-20, -31)), ((12, -32), (20, -31)))
SHRUG = (((-13, -27), (-21, -34)), ((13, -27), (21, -34)))

def boy(x, y=74, s=1.1, **k): return body(x, y, s, GOLD, NAVY, BROWN, **{'head': 1.35, **k})
def girl(x, y=74, s=1.1, **k): return body(x, y, s, CLAY, TEAL, TAN, woman=True, **{'head': 1.35, **k})
def man(x, y=74, s=1.15, **k): return body(x, y, s, NAVY, BROWN, BROWN, **k)
def woman(x, y=74, s=1.12, **k): return body(x, y, s, PLUM, GOLD, TAN, woman=True, **k)
def arrow(x1, x2, y, c=CLAY): return [(c, 3.4, f'M{x1},{y}H{x2-5}'), (c, poly((x2-8, y-5), (x2, y), (x2-8, y+5)))]
def mood(x, y, up, s=1): return [(DARK, circ(x-3*s, y-1, 1)+circ(x+3*s, y-1, 1)), (DARK, 1.2, f'M{n(x-3*s)},{n(y+(4 if up else 5.5))}q{n(3*s)},{3 if up else -3} {n(6*s)},0')]
def shine(x, y): return [(GOLD, star(x, y, 5))]

# Things to hold, about 20 across, with their middle at x,y.
def ball(x, y): return [(CLAY, circ(x, y, 8)), (CREAM, 1.8, f'M{x-7},{y-3}q7,6 14,0')]
def mango(x, y): return move([(ORANGE, 'M40,36q14,-20 34,-12q16,8 8,28q-8,18 -28,16q-22,-2 -14,-32Z'), (BROWN, 4, 'M52,24v-8'), (TEAL, 'M52,18q10,-8 18,0q-8,8 -18,0Z')], x-22, y-16, .37)
def book(x, y): return [(CLAY, box(x-8, y-10, 16, 20, 1.5)), (WHITE, box(x+5.5, y-9, 2, 18)), (GOLD, box(x-5, y-6, 8, 4))]
def bat(x, y): return [(BROWN, 3, f'M{x},{y+5}V{y-3}'), (ORANGE, box(x-3.5, y-29, 7, 27, 2))]
def banana(x, y): return [('F7D63E', f'M{x-10},{y-9}Q{x-6},{y+5} {x+10},{y+3}Q{x+3},{y+12} {x-7},{y+7}Q{x-14},{y} {x-10},{y-9}Z'), (BROWN, 2.4, f'M{x-10},{y-9}l-1,-3')]
def flower(x, y): return [(TEAL, 2.4, f'M{x},{y+6}V{y-12}'), (ROSE, ''.join(circ(x+dx, y-16+dy, 4.2) for dx, dy in ((0, -5), (5, -1), (3, 4.5), (-3, 4.5), (-5, -1)))), (GOLD, circ(x, y-16, 3))]
def umbrella(x, y): return [(BROWN, 2.2, f'M{x},{y+3}V{y-22}'), (CLAY, f'M{x-15},{y-20}A15,14 0 0,1 {x+15},{y-20}q-3.75,-3 -7.5,0q-3.75,-3 -7.5,0q-3.75,-3 -7.5,0q-3.75,-3 -7.5,0Z')]
def puddle(x, y, w): return (WATER, circ(x, y, w, 3))
def rain(*xs): return [(WATER, 2, ''.join(f'M{x},{y}l-3,8' for x, y in xs))]

def thought(x, y, w, h):
    """A cloud with a white middle, and the small ones that lead to a head at the left."""
    return [(WHITE, circ(x-w*.27, y+2, w*.24, h*.4)+circ(x, y-h*.12, w*.3, h*.42)+circ(x+w*.27, y+2, w*.24, h*.4)+circ(x, y+h*.18, w*.34, h*.34)), (WHITE, circ(x-w*.5-4, y-h*.22, 3.4)+circ(x-w*.5-11, y-h*.3, 2))]

def add(pic, P):
    def scene(name, x, y, s): b, shapes = P[name]; return move([(b, box(0, 0, 120, 80))] + [(c[:6], w, d) for c, w, d in shapes], x, y, s)
    def around(c, *rooms):
        """Colour everywhere but in the rooms, each left, top, width and height. They run the other way round, which leaves them open."""
        return (c, 'M0,0H120V80H0Z' + ''.join(f'M{x},{y}V{n(y+h)}H{n(x+w)}V{y}Z' for x, y, w, h in rooms))
    def edges(*rooms, c=NAVY): return (c, 1.6, ''.join(box(*r) for r in rooms))
    def then(name, a, b, back=CREAM, marks=True):
        """[a], and [b] after it: one dot and two dots, since words are read from the left in one script and from the right in the other."""
        rooms = (3, 9, 55.2, 36.8), (61.8, 9, 55.2, 36.8)
        dots = [(NAVY, circ(30, 62, 4)+circ(84, 62, 4)+circ(95, 62, 4))] if marks else []
        pic(name, back, *scene(a, 3, 9, .46), *scene(b, 61.8, 9, .46), around(back, *rooms), edges(*rooms), *dots, *arrow(42, 74, 62))
    def dream(name, who, scene_, back):
        room = (48, 6, 66, 44)
        pic(name, back, *scene(scene_, 48, 6, .55), around(back, room), (WHITE, 4, box(*room, 5)), (WHITE, circ(42.5, 17, 3)+circ(37, 15, 1.9)), GROUND, *who)

    # ---- Wanting a thing, or having it.
    for who, one, back in (('boy', boy, SKY), ('girl', girl, MINT)):
        for what, thing in (('mango', mango), ('book', book)):
            pic(f'gr_{who}_wants_{what}', back, GROUND, *one(26, arms=SHRUG), *thought(82, 28, 60, 42), *move(thing(0, 0), 82, 28, 1.5))
            pic(f'gr_{who}_has_{what}', back, GROUND, *one(54, arms=ONE_OUT), *move(thing(0, 0), 81, 38, 1.3))
    # ---- Wanting to do something. Doing it is among the older pictures.
    dream('gr_boy_wants_sleep', boy(22), 'si_boy_sleep', MINT); dream('gr_boy_wants_eat', boy(22), 'si_boy_eat', ROSE)
    dream('gr_girl_wants_read', girl(22), 'si_girl_read', SKY); dream('gr_girl_wants_drink', girl(22), 'si_girl_drink', MINT)

    # ---- Able to, or not. What makes the difference can be seen.
    UP = (((-11, -44), (-9, -58)), ((11, -44), (9, -58)))
    pic('gr_can_lift', SKY, GROUND, *man(60, 76, 1.05, arms=UP), (GREY, 'M42,14Q44,3 58,3Q76,2 78,14Z'))
    pic('gr_cannot_lift', SKY, GROUND, *man(28, 74, 1.1, lean=30, arms=(((20, -30), (25, -20)), ((21, -28), (26, -15)))), (GREY, 'M54,72Q50,30 78,22Q112,20 114,72Z'), (STEEL, 3, 'M68,40Q74,32 84,32'), (WATER, circ(34, 14, 2, 3)+circ(27, 10, 2, 3)+circ(46, 13, 2, 3)))
    HANG = lambda y: [(BROWN, 5, f'M120,{y-12}Q96,{y-18} 76,{y-10}'), (TEAL, circ(112, y-16, 13)+circ(94, y-19, 9)), (BROWN, 1.8, f'M78,{y-10}V{y-4}'), *mango(78, y+2)]
    pic('gr_can_reach', MINT, GRASS, (BROWN, box(104, 8, 12, 60)), *HANG(28), *girl(58, 74, arms=(((-9, -33), (-9, -24)), ((12, -36), (16, -37)))))
    pic('gr_cannot_reach', MINT, GRASS, (BROWN, box(104, 0, 12, 68)), *HANG(14), *girl(58, 74, .82, arms=(((-9, -42), (-11, -54)), ((10, -42), (13, -54)))))
    DOOR = [(BROWN, box(70, 8, 38, 60, 1)), (TAN, box(74, 12, 30, 56)), (BROWN, 1.6, box(80, 18, 18, 16)+box(80, 44, 18, 18))]
    pic('gr_can_open', CREAM, GROUND, *DOOR, (DARK, circ(78, 39, 2.4)), *boy(38, arms=(((-9, -34), (-9, -25)), ((12, -33), (18, -34)))), (GOLD, 3, circ(60, 34, 4)+'M64,34H75M70,34v5M74,34v5'))
    pic('gr_cannot_open', CREAM, GROUND, *DOOR, (NAVY, 4, 'M70,40H108'), (GREY, 3, 'M84,40v-3a5,5 0 0,1 10,0v3'), (GOLD, box(80, 39, 18, 15, 2)), (DARK, circ(89, 45, 2)), *boy(38, arms=SHRUG))
    RIVER = [(LEAF, box(0, 56, 42, 24)+box(86, 56, 34, 24)), (WATER, box(42, 60, 44, 20)), (SKY, 2, 'M48,68q4,-3 8,0t8,0M64,75q4,-3 8,0t8,0')]
    pic('gr_can_cross', SAND, *RIVER, (BROWN, 'M34,56H94V61H34Z'), (BROWN, 2.6, 'M38,56V44M52,56V44M76,56V44M90,56V44M36,45H92'), *woman(22, 57, .88))
    pic('gr_cannot_cross', SAND, *RIVER, *woman(22, 57, .88, arms=SHRUG))

    # ---- Having to, or not needing to.
    rag = lambda x, y, c, dirty: [(c, f'M{x-8},{y-9}l-5,5l4,4l2,-2v11h14v-11l2,2l4,-4l-5,-5q-8,4 -16,0Z')] + ([(BROWN, circ(x-3, y+3, 2.6)+circ(x+3, y-2, 2)+circ(x+3, y+5, 1.7))] if dirty else [])
    pic('gr_must_wash', ROSE, GROUND, *woman(28), (TAN, 'M52,60H112L106,76H58Z'), *rag(68, 56, WHITE, True), *rag(94, 56, SKY, True), *rag(81, 48, GOLD, True))
    pic('gr_neednt_wash', ROSE, GROUND, *woman(28), (BROWN, 1.6, 'M46,18H118'), *rag(62, 30, WHITE, False), *rag(84, 30, SKY, False), *rag(106, 30, GOLD, False), *shine(73, 52), *shine(98, 54))
    pic('gr_must_sweep', SKY, (TAN, box(0, 62, 120, 18)), *girl(28), (BROWN, 3, 'M56,18V52'), (ORANGE, 'M52,50h8l5,18h-18Z'), (BROWN, circ(76, 72, 3)+circ(88, 67, 2.4)+circ(108, 73, 3)+circ(98, 75, 2)), (WHITE, poly((80, 74), (86, 71), (89, 77), (83, 78))+poly((100, 65), (107, 64), (106, 69))), (LEAF, circ(94, 71, 4, 2)+circ(72, 66, 4, 2)))
    pic('gr_neednt_sweep', SKY, (TAN, box(0, 62, 120, 18)), *girl(28), (BROWN, 3, 'M56,18V52'), (ORANGE, 'M52,50h8l5,18h-18Z'), *shine(78, 70), *shine(94, 66), *shine(109, 72))
    HANDS = (((-13, -30), (-15, -42)), ((13, -30), (15, -42)))
    big = lambda x, c: [(c, box(x-8, 24, 16, 18, 5)), (c, 4.4, f'M{x-6},26V15M{x-2},25V11M{x+2},25V11M{x+6},26V15')]
    pic('gr_must_hands', MINT, GROUND, *boy(28, arms=HANDS), *[q for x in (74, 100) for q in big(x, TAN)], (DARK, circ(71, 30, 4)+circ(78, 37, 3)+circ(97, 36, 4)+circ(103, 28, 3)+circ(72, 16, 2)+circ(102, 16, 2)))
    pic('gr_neednt_hands', MINT, GROUND, *boy(28, arms=HANDS), *[q for x in (74, 100) for q in big(x, TAN)], *shine(87, 14), *shine(87, 50), *shine(113, 46))
    BUCKET = [(GREY, 2.4, 'M64,38Q84,8 104,38'), (STEEL, 'M62,38H106L99,74H69Z')]
    pic('gr_must_water', CREAM, GROUND, *man(28), *BUCKET, (NAVY, circ(84, 38, 22, 6)), (GREY, circ(84, 40, 17, 3.4)))
    pic('gr_neednt_water', CREAM, GROUND, *man(28), *BUCKET, (WATER, circ(84, 38, 22, 6)), (WHITE, 1.8, 'M72,37q5,-3 10,0t10,0'), (WATER, circ(64, 48, 2, 3)+circ(104, 46, 2, 3)))

    # ---- The same thing for two reasons.
    TEARS = lambda x, y: [(WATER, circ(x-5, y+4, 1.8, 3)+circ(x+5, y+4, 1.8, 3)+circ(x-7, y+11, 1.6, 2.6)+circ(x+7, y+11, 1.6, 2.6))]
    pic('gr_cry_fell', MINT, GROUND, *boy(50, 74, 1.3, hip=(0, -8), legs=(((13, -20), (24, -1)), ((12, -5), (26, 0))), arms=(((-9, -14), (-10, -2)), ((8, -20), (13, -18)))), *mood(50, 26, False, 1.1), *TEARS(50, 26), (CLAY, circ(66, 50, 3.4)), (GREY, 'M88,74q2,-13 12,-12q10,1 12,12Z'), (WHITE, 2.2, 'M80,52l6,-6M84,60h8M74,46l2,-8'))
    pic('gr_cry_balloon', MINT, GROUND, *boy(40, 74, 1.1, arms=(((-9, -34), (-9, -25)), ((12, -34), (18, -42)))), *mood(40, 15, False, 1.1), *TEARS(40, 15), (NAVY, 1.2, 'M60,28Q70,40 82,33'), (CLAY, poly((84, 24), (92, 27), (88, 34))+poly((98, 14), (105, 18), (99, 24))+poly((76, 10), (84, 12), (79, 18))+poly((104, 32), (111, 34), (105, 40))), (GOLD, 2.6, 'M92,18l-3,-8M99,29l9,-3M90,38l2,8M84,19l-8,3'))
    pic('gr_happy_gift', GOLD, (CREAM, box(0, 66, 120, 14)), *body(40, 74, 1.1, TEAL, NAVY, BROWN, head=1.35, arms=(((12, -32), (18, -28)), ((13, -30), (20, -24)))), *mood(40, 15, True, 1.1), (CLAY, box(60, 34, 30, 24, 1)), (CREAM, box(73, 34, 4, 24)+box(60, 44, 30, 4)), (CREAM, 2.6, 'M75,34q-12,-12 -12,-3t12,3q12,-12 12,-3t-12,3'))
    pic('gr_happy_balloon', GOLD, (CREAM, box(0, 66, 120, 14)), *body(40, 74, 1.1, TEAL, NAVY, BROWN, head=1.35, arms=(((-9, -34), (-9, -25)), ((12, -34), (19, -38)))), *mood(40, 15, True, 1.1), (NAVY, 1.2, 'M61,32Q76,62 86,44'), (CLAY, circ(86, 22, 15, 18)), (CLAY, poly((86, 38), (82, 44), (90, 44))), (ROSE, circ(80, 15, 3, 5)))
    INSIDE = lambda *out: [*out, around(CREAM, (62, 8, 50, 42)), (BROWN, 3, box(62, 8, 50, 42)+'M87,8V50'), (SAND, box(0, 70, 120, 10))]
    pic('gr_in_rain', CREAM, *INSIDE((GREY, box(62, 8, 50, 42)), (NAVY, circ(74, 14, 12, 7)+circ(98, 13, 13, 7)), *rain((72, 24), (82, 28), (94, 24), (104, 28), (76, 38), (98, 38), (108, 40))), *girl(32, 76, 1.1))
    pic('gr_in_ill', CREAM, *INSIDE((SKY, box(62, 8, 50, 42)), (GOLD, circ(100, 20, 7)), (LEAF, circ(76, 56, 20, 16)+circ(104, 56, 18, 12))), (BROWN, box(4, 60, 104, 8, 2)+box(4, 40, 6, 36)+box(102, 54, 6, 22)), (WHITE, box(11, 47, 26, 13, 5)), (DARK, circ(24, 46, 11)), (TAN, circ(26, 46, 9.5)), (DARK, 1.4, 'M21,45h4M28,45h4M25,52q3,-2 5,0'), (CLAY, 2.6, 'M31,51L42,44'), (CLAY, circ(20, 49, 1.8)+circ(33, 48, 1.8)), (TEAL, box(36, 48, 66, 14, 5)))
    RUN = dict(lean=18, arms=(((-6, -31), (-14, -36)), ((14, -32), (18, -42))), legs=(((-8, -16), (-20, -17)), ((11, -20), (13, -4))))
    pic('gr_run_bus', SKY, (GREY, box(0, 66, 120, 14)), *man(26, 74, 1.1, **RUN), (CLAY, box(60, 18, 70, 48, 5)), (SKY, box(66, 26, 13, 14, 1)+box(84, 26, 13, 14, 1)+box(102, 26, 13, 14, 1)), (CREAM, box(60, 46, 70, 4)), (DARK, circ(76, 67, 8)+circ(110, 67, 8)), (SAND, circ(76, 67, 3)+circ(110, 67, 3)), (WHITE, circ(54, 64, 4)+circ(47, 67, 3)))
    pic('gr_run_dog', SKY, (GREY, box(0, 66, 120, 14)), *man(84, 74, 1.1, **RUN), *move([(c[:6], w, d) for c, w, d in P['dog'][1][1:]], -6, 25, .66))

    # ---- If it rains, if the sun comes out.
    for sky, first in (('rain', 'rain'), ('sun', 'si_sun_bright')):
        for what, after in (('tea', 'si_girl_drink'), ('read', 'si_girl_read'), ('sleep', 'si_boy_sleep'), ('play', 'play')):
            then(f'gr_if_{sky}_{what}', first, after, CREAM if sky == 'sun' else STEEL, marks=False)

    # ---- What comes first. Each pair both ways round.
    for name, a, b in (('eat_sleep', 'si_boy_eat', 'si_boy_sleep'), ('eat_read', 'si_girl_eat', 'si_girl_read'), ('drink_play', 'si_boy_drink', 'play'), ('cook_sweep', 'cook', 'sweep'),
                       ('drink_sleep', 'si_boy_drink', 'si_boy_sleep'), ('drink_read', 'si_girl_drink', 'si_girl_read'), ('wash_cook', 'wash', 'cook'), ('cut_listen', 'cut', 'listen')):
        x, y = name.split('_'); then(f'gr_{x}_then_{y}', a, b); then(f'gr_{y}_then_{x}', b, a)

    # ---- This and that, only one of them, or neither.
    for who, one, back, (a, left), (b, right) in (('boy', boy, MINT, ('ball', ball), ('bat', bat)), ('girl', girl, SKY, ('banana', banana), ('flower', flower))):
        for has in ('both', a, b, 'none'):
            pic(f'gr_{who}_{has}' + ('' if has in ('both', 'none') else '_only'), back, GROUND, *one(60, 75, 1.1, arms=SHRUG if has == 'none' else BOTH_OUT),
                *(move(left(0, 0), 32, 41, 1.2) if has in ('both', a) else []), *(move(right(0, 0), 84, 42, 1.2) if has in ('both', b) else []))

    # ---- The one who stands and the one who sits: which of them has it?
    for who, one, back, things in (('boy', boy, SAND, (('ball', ball), ('umbrella', umbrella))), ('girl', girl, CREAM, (('flower', flower), ('book', book)))):
        for what, thing in things:
            for pose in ('stand', 'sit'):
                hold = (((-9, -34), (-9, -25)), ((11, -33), (18, -32))); held = ((5, -26), (12, -24)); lap = (((5, -26), (12, -19)), ((6, -26), (14, -19))); sat = (((5, -26), (12, -19)), ((9, -26), (19, -27)))
                pic(f'gr_{who}_{pose}_{what}', back, (MINT, box(0, 68, 120, 12)), *one(26, 75, 1.1, **({'arms': hold} if pose == 'stand' else {})), *stool(80, 75, 17), *one(80, 75, 1.1, **{**SIT, 'arms': sat if pose == 'sit' else lap}),
                    *(thing(48 if what != 'umbrella' else 50, 39 if what in ('ball', 'book') else 42) if pose == 'stand' else thing(103 if what != 'umbrella' else 104, 45 if what in ('ball', 'book') else 46)))
