"""The pictures of "Hear it and do it" (commands.txt): one person doing each thing. draw.py writes them into art.txt with the rest."""

def add(pic, circ, box, poly):
    NAVY, TEAL, GOLD, CLAY, CREAM, ROSE, MINT, SKY, SAND, WHITE, DARK, SKIN, WOOD = '1F3A4D', '2F6B5E', 'E9B44C', 'C8553D', 'FBF1DD', 'E3A18F', 'BFD8CF', 'C9DDE6', 'EBD9B4', 'FFFFFF', '14293A', 'B27B54', '8A5A3C'
    path = lambda *p: 'M' + 'L'.join(f'{x:g},{y:g}' for x, y in p)
    FLOOR = (SAND, box(0, 70, 120, 10))

    def arrow(a, b, colour=CLAY):
        """From a to b, with a point at b."""
        dx, dy = b[0] - a[0], b[1] - a[1]; d = (dx * dx + dy * dy) ** .5; ux, uy = dx / d, dy / d
        return [(colour, 3.2, path(a, (b[0] - 5 * ux, b[1] - 5 * uy))), (colour, poly(b, (b[0] - 8 * ux - 5 * uy, b[1] - 8 * uy + 5 * ux), (b[0] - 8 * ux + 5 * uy, b[1] - 8 * uy - 5 * ux)))]
    def lines(d, colour=GOLD): return [(colour, 2.4, d)]

    # ---- The whole person, in lines: where the head, the neck and the hips are, then each arm as elbow and hand, and each leg as knee and foot.
    def whole(head, neck, hip, arms, legs, side=0, back=False):
        x, y = head; out = []
        def arm(a): return [(TEAL, 5.4, path(neck_at(a), a[0], a[1])), (SKIN, circ(*a[1], 3.3))]
        def neck_at(a): return (neck[0] + (3.5 if a[0][0] > neck[0] else -3.5 if a[0][0] < neck[0] else 0), neck[1] + 3)
        for knee, foot in legs: out += [(NAVY, 6.4, path(hip, knee, foot)), (DARK, 4.6, path(foot, (foot[0] + (4 if side >= 0 else -4), foot[1])))]
        out += [(SKIN, 5, path((neck[0], neck[1] - 3), neck)), (TEAL, 13, path((neck[0], neck[1] + 6), (hip[0], hip[1] - 3)))]
        for a in arms: out += arm(a)
        out += [(SKIN, circ(x, y, 7.6))]
        if back: return out + [(DARK, circ(x, y - .6, 8))]
        out += [(DARK, f'M{x-8},{y}a8,8 0 0,1 16,0q-3,-4 -8,-4t-8,4Z')]
        eyes = [x + 4] if side > 0 else [x - 4] if side < 0 else [x - 2.8, x + 2.8]
        return out + [(DARK, ''.join(circ(e, y + 1, 1) for e in eyes)), (DARK, 1.2, f'M{x-2+side*3},{y+4}q2,1.6 4,0')]
    UP = dict(head=(60, 16), neck=(60, 27), hip=(60, 47)); FEET = [((57, 58), (56, 69)), ((63, 58), (64, 69))]; DOWN = [((51, 37), (50, 47)), ((69, 37), (70, 47))]
    def chair(x): return [(WOOD, 3.4, path((x - 9, 28), (x - 9, 69))), (WOOD, 3.4, path((x + 11, 53), (x + 11, 69))), (WOOD, 4, path((x - 9, 53), (x + 11, 53)))]
    def seated(x, arms=None): return whole((x, 24), (x, 35), (x, 50), arms or [((x + 7, 43), (x + 14, 47))], [((x + 17, 50), (x + 17, 69))], side=1)

    pic('do_stand', MINT, FLOOR, *chair(38), *whole(**{**UP, 'head': (66, 16), 'neck': (66, 27), 'hip': (66, 47)}, arms=[((58, 37), (57, 47)), ((74, 37), (75, 47))], legs=[((63, 58), (62, 69)), ((69, 58), (70, 69))]), *arrow((94, 58), (94, 22)))
    pic('do_sit', SKY, FLOOR, *chair(48), *seated(48), *arrow((92, 18), (92, 50)))
    pic('do_clap', CREAM, FLOOR, *whole(**UP, arms=[((49, 38), (58, 36)), ((71, 38), (62, 36))], legs=FEET), *lines('M46,28L41,24M43,37H36M74,28L79,24M77,37H84'))
    pic('do_hand_up', SKY, FLOOR, *whole(**UP, arms=[DOWN[0], ((73, 22), (74, 7))], legs=FEET), *arrow((92, 36), (92, 10)))
    pic('do_hand_down', SAND, (MINT, box(0, 70, 120, 10)), *whole(**UP, arms=[DOWN[0], ((70, 38), (71, 50))], legs=FEET), *arrow((92, 16), (92, 46)))
    pic('do_walk', MINT, FLOOR, *whole((52, 16), (52, 27), (51, 47), [((43, 35), (39, 43)), ((61, 36), (67, 41))], [((57, 57), (65, 67)), ((45, 58), (36, 67))], side=1), *arrow((78, 40), (104, 40)))
    pic('do_stop', ROSE, FLOOR, *whole((48, 16), (48, 27), (48, 47), [((41, 37), (40, 47)), ((59, 32), (70, 27))], [((46, 58), (45, 69)), ((51, 58), (52, 69))], side=1), (CLAY, box(84, 10, 5, 60, 2)), (SKIN, box(68, 19, 5, 12, 2)))
    pic('do_turn', CREAM, FLOOR, *whole(**UP, arms=DOWN, legs=FEET, back=True), (CLAY, 3.2, 'M36,38Q34,60 60,62Q82,62 85,46'), (CLAY, poly((86, 36), (80, 47), (91, 47))))

    # ---- The head and shoulders, for what is done with the face.
    def face(mouth, eyes=None, nose=True, x=60, y=38):
        eyes = eyes or [(WHITE, circ(x - 8, y - 1, 4, 3) + circ(x + 8, y - 1, 4, 3)), (DARK, circ(x - 8, y - 1, 2) + circ(x + 8, y - 1, 2))]
        return [(TEAL, f'M{x-32},80Q{x-32},66 {x-10},64H{x+10}Q{x+32},66 {x+32},80Z'), (SKIN, box(x - 7, y + 14, 14, 16, 3)), (SKIN, circ(x - 21, y + 1, 4, 5.5) + circ(x + 21, y + 1, 4, 5.5)), (SKIN, circ(x, y, 20, 22)),
                (DARK, f'M{x-21},{y-3}C{x-22},{y-32} {x+22},{y-32} {x+21},{y-3}Q{x+17},{y-13} {x},{y-12}Q{x-17},{y-13} {x-21},{y-3}Z'), *eyes, *([(WOOD, 1.8, f'M{x},{y+1}q3,5 -1,6')] if nose else []), *mouth]
    SMILE = [(DARK, 2, 'M54,51q6,4 12,0')]
    pic('do_head', SKY, *face(SMILE), (TEAL, 11, path((90, 78), (101, 44), (88, 24))), (WOOD, circ(67, 12.5, 12.2, 6.2)), (SKIN, 8, path((88, 24), (76, 15))), (SKIN, circ(67, 12.5, 11, 5)))
    pic('do_nose', CREAM, *face(SMILE), (TEAL, 11, path((88, 78), (92, 64), (82, 55))), (WOOD, 6.6, path((76, 51), (63.5, 44.5))), (WOOD, circ(77, 52, 7.4)), (SKIN, circ(77, 52, 6.2)), (SKIN, 4.4, path((76, 51), (63.5, 44.5))))
    pic('do_ear', MINT, *face(SMILE), (TEAL, 11, path((90, 78), (102, 58), (92, 48))), (WOOD, 6.6, path((88, 40), (80, 34)) + path((88, 44), (80, 44))), (WOOD, circ(89, 42, 7.2)), (SKIN, circ(89, 42, 6)), (SKIN, 4.4, path((88, 40), (80, 34)) + path((88, 44), (80, 44))))
    def gaze(dy): return [(WHITE, circ(52, 37, 4.6, 4.2) + circ(68, 37, 4.6, 4.2)), (DARK, circ(52, 37 + dy, 2.2) + circ(68, 37 + dy, 2.2))]
    pic('do_look_up', SKY, *face(SMILE, gaze(-2.2)), *arrow((98, 38), (98, 8)), *arrow((22, 38), (22, 8)))
    pic('do_look_down', SAND, *face(SMILE, gaze(2.2)), *arrow((98, 12), (98, 42)), *arrow((22, 12), (22, 42)))
    pic('do_mouth_open', ROSE, *face([(DARK, circ(60, 52, 7, 6)), (CLAY, circ(60, 55, 4.4, 2.4))]))
    pic('do_mouth_shut', MINT, *face([(DARK, 2.4, 'M53,52H67')]))
    pic('do_laugh', GOLD, *face([(DARK, 'M48,47H72Q70,59 60,59T48,47Z'), (WHITE, 'M50,47H70L69,50.5H51Z')], [(DARK, 2.4, 'M47,38q5,-5 10,0M63,38q5,-5 10,0')]), *lines('M28,20L20,14M24,34H14M92,20L100,14M96,34H106', CREAM))
    pic('do_eyes', NAVY, *face(SMILE, [(DARK, 2.2, 'M47,37q5,4 10,0M63,37q5,4 10,0')]))

    # ---- With a book. The person is on the left, and a table on the right.
    TABLE = [(WOOD, box(72, 56, 44, 5, 1)), (WOOD, box(77, 61, 4, 19) + box(107, 61, 4, 19))]
    def shut(x, y, w=22, h=16): return [(CLAY, box(x, y, w, h, 1.5)), (WHITE, box(x + 2, y + h - 3.4, w - 2, 2.2)), (GOLD, box(x + 5, y + 3.5, w - 10, 3))]
    def flat(x, y): return [(CLAY, box(x, y, 26, 6, 1)), (WHITE, box(x + 3, y + 1.6, 23, 2.8))]
    def opened(x, y): return [(CLAY, poly((x - 20, y - 8), (x, y - 5), (x + 20, y - 8), (x + 20, y + 10), (x, y + 13), (x - 20, y + 10))), (WHITE, poly((x - 18, y - 9), (x, y - 5), (x, y + 11), (x - 18, y + 8))), (WHITE, poly((x + 18, y - 9), (x, y - 5), (x, y + 11), (x + 18, y + 8))), (NAVY, 1.3, f'M{x},{y-5}V{y+11}M{x-14},{y-3}L{x-4},{y-1}M{x-14},{y+2}L{x-4},{y+4}M{x+14},{y-3}L{x+4},{y-1}M{x+14},{y+2}L{x+4},{y+4}')]
    def bust(x=34, y=24, look=0, down=False):
        return [(TEAL, f'M{x-19},80V{y+30}Q{x-19},{y+16} {x},{y+16}Q{x+19},{y+16} {x+19},{y+30}V80Z'), (SKIN, box(x - 4, y + 8, 8, 11, 3)), (SKIN, circ(x, y, 11.5)), (DARK, f'M{x-12},{y+1}a12,12 0 0,1 24,0q-5,-6 -12,-6t-12,6Z'),
                (DARK, circ(x - 4 + look, y + (3 if down else 1), 1.4) + circ(x + 4 + look, y + (3 if down else 1), 1.4)), (DARK, 1.5, f'M{x-3+look},{y+6.5}q3,2 6,0')]
    def reach(x, *to): return [(TEAL, 9, path((x + 13, 47), *to)), (SKIN, circ(*to[-1], 5))]
    pic('do_book_take', MINT, *TABLE, *bust(look=2), *shut(76, 24), *reach(34, (62, 52), (76, 40)), *arrow((108, 50), (108, 18)))
    pic('do_book_put', SKY, *TABLE, *bust(look=2, down=True), *flat(76, 50), *reach(34, (60, 56), (74, 50)), *arrow((104, 14), (104, 42)))
    pic('do_book_open', CREAM, *bust(60, 20, down=True), *opened(60, 56), (SKIN, circ(39, 60, 5) + circ(81, 60, 5)), *arrow((34, 46), (12, 46)), *arrow((86, 46), (108, 46)))
    pic('do_book_shut', SAND, *bust(60, 20, down=True), *shut(46, 46, 28, 21), (SKIN, circ(45, 58, 5) + circ(75, 58, 5)), *arrow((14, 56), (36, 56)), *arrow((106, 56), (84, 56)))
    pic('do_book_read', MINT, *bust(60, 20, down=True), *opened(60, 58), (SKIN, circ(39, 62, 5) + circ(81, 62, 5)))
    pic('do_book_give', ROSE, *bust(28, 26, look=3), *shut(66, 34), *reach(28, (54, 50), (66, 44)), (TEAL, 0, 'M120,40h-12v20h12Z'), (WOOD, 6, path((110, 50), (98, 52))), (WOOD, 3, path((100, 50), (93, 46))), (WOOD, 3, path((99, 53), (91, 53))), *arrow((66, 22), (96, 22), GOLD))
    pic('do_book_head', GOLD, *bust(60, 34), *flat(47, 15), (TEAL, 8, path((76, 60), (92, 44), (84, 26))), (TEAL, 8, path((44, 60), (28, 44), (36, 26))), (SKIN, circ(76, 19, 4.6) + circ(44, 19, 4.6)), (SKIN, 6, path((84, 26), (77, 20))), (SKIN, 6, path((36, 26), (43, 20))))

    # ---- Around the room.
    def door(x, is_open=False):
        frame = [(WOOD, box(x - 3, 9, 34, 61)), (NAVY if is_open else GOLD, box(x, 12, 28, 58))]
        return frame + ([(GOLD, poly((x + 28, 12), (x + 42, 18), (x + 42, 76), (x + 28, 70))), (NAVY, circ(x + 39, 46, 1.8))] if is_open else [(WOOD, 1.6, box(x + 5, 18, 18, 18) + box(x + 5, 42, 18, 20)), (NAVY, circ(x + 4, 41, 2))])
    def walking(x): return whole((x, 18), (x, 29), (x - 1, 48), [((x - 8, 37), (x - 12, 45)), ((x + 9, 38), (x + 14, 42))], [((x + 5, 58), (x + 12, 67)), ((x - 7, 59), (x - 15, 67))], side=1)
    def reaching(x, hand): return whole((x, 18), (x, 29), (x, 48), [((x - 6, 39), (x - 7, 48)), (((x + hand[0]) / 2 + 2, hand[1] + 1), hand)], [((x - 2, 59), (x - 3, 69)), ((x + 3, 59), (x + 4, 69))], side=1)
    pic('do_door_go', SKY, FLOOR, *walking(26), *arrow((46, 30), (72, 30)), *door(82))
    pic('do_door_open', MINT, FLOOR, *door(48, True), *whole((104, 18), (104, 29), (104, 48), [((111, 39), (112, 48)), ((97, 39), (90, 45))], [((102, 59), (101, 69)), ((107, 59), (108, 69))], side=-1))
    pic('do_door_shut', CREAM, FLOOR, *door(66), *reaching(42, (66, 42)))
    pic('do_chair_sit', ROSE, FLOOR, *chair(58), *seated(58))
    def bulb(x, y, on): return [(WOOD, 2, path((x, 0), (x, y - 11))), (WOOD, box(x - 5, y - 12, 10, 6, 1)), ((GOLD if on else 'BFC6C9'), circ(x, y, 9))] + (lines(f'M{x-14},{y}H{x-20}M{x+14},{y}H{x+20}M{x-10},{y+10}l-4,4M{x+10},{y+10}l4,4M{x},{y+14}v6') if on else [])
    SWITCH = lambda up: [(WHITE, box(72, 30, 10, 14, 2)), (CLAY, box(75, 32 if up else 37, 4, 5, 1))]
    pic('do_light_on', CREAM, FLOOR, *SWITCH(True), *reaching(48, (71, 38)), *bulb(98, 22, True))
    pic('do_light_off', '5B7180', (NAVY, box(0, 70, 120, 10)), *SWITCH(False), *reaching(48, (71, 38)), *bulb(98, 22, False))
    pic('do_window', SAND, (MINT, box(0, 70, 120, 10)), (WOOD, box(62, 12, 50, 44, 1)), (SKY, box(65, 15, 44, 38)), (GOLD, circ(98, 24, 5)), (TEAL, 'M65,53V44Q76,34 88,43T109,40V53Z'), (WOOD, box(86, 15, 2.6, 38)), *whole((40, 18), (40, 29), (40, 48), [((34, 39), (33, 48)), ((50, 42), (60, 55))], [((38, 59), (37, 69)), ((43, 59), (44, 69))], side=1), *lines('M52,19H58', CLAY))
