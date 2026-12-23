package one.zerosixteen.stackconnect.feature.projects.editor

import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.projects_icon_section_general
import one.zerosixteen.stackconnect.core.resources.projects_icon_section_leisure
import one.zerosixteen.stackconnect.core.resources.projects_icon_section_media
import one.zerosixteen.stackconnect.core.resources.projects_icon_section_nature
import one.zerosixteen.stackconnect.core.resources.projects_icon_section_technology
import one.zerosixteen.stackconnect.core.resources.projects_icon_section_work
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_airplane
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_atom
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_bell
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_bolt
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_book
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_briefcase
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_bug
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_buildings
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_calendar
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_camera
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_car
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_cart
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_chart
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_chat
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_clock
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_cloud
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_code
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_coffee
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_cpu
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_creditcard
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_dumbbell
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_education
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_film
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_flag
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_flame
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_folder
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_food
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_game
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_gift
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_globe
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_hammer
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_headphones
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_health
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_heart
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_house
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_leaf
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_mail
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_map
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_money
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_music
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_paintbrush
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_paperplane
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_paw
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_photo
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_puzzle
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_run
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_server
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_shield
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_sparkles
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_stack
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_star
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_sun
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_terminal
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_tools
import one.zerosixteen.stackconnect.core.resources.projects_icon_symbol_trophy
import org.jetbrains.compose.resources.StringResource

/** A symbol a project can have. [name] is what iOS calls it: it is what is stored, also in a backup. */
internal class IconChoice(val name: String, val title: StringResource)

internal class IconSection(val title: StringResource, val choices: List<IconChoice>)

/** The symbols in the order of iOS. */
internal val iconSections = listOf(
    IconSection(
        Res.string.projects_icon_section_general,
        listOf(
            IconChoice("square.stack.3d.up.fill", Res.string.projects_icon_symbol_stack),
            IconChoice("bolt.fill", Res.string.projects_icon_symbol_bolt),
            IconChoice("star.fill", Res.string.projects_icon_symbol_star),
            IconChoice("heart.fill", Res.string.projects_icon_symbol_heart),
            IconChoice("folder.fill", Res.string.projects_icon_symbol_folder),
            IconChoice("sparkles", Res.string.projects_icon_symbol_sparkles),
            IconChoice("flag.fill", Res.string.projects_icon_symbol_flag),
            IconChoice("trophy.fill", Res.string.projects_icon_symbol_trophy),
            IconChoice("puzzlepiece.fill", Res.string.projects_icon_symbol_puzzle),
        ),
    ),
    IconSection(
        Res.string.projects_icon_section_work,
        listOf(
            IconChoice("briefcase.fill", Res.string.projects_icon_symbol_briefcase),
            IconChoice("chart.bar.fill", Res.string.projects_icon_symbol_chart),
            IconChoice("cart.fill", Res.string.projects_icon_symbol_cart),
            IconChoice("creditcard.fill", Res.string.projects_icon_symbol_creditcard),
            IconChoice("dollarsign.circle.fill", Res.string.projects_icon_symbol_money),
            IconChoice("gift.fill", Res.string.projects_icon_symbol_gift),
            IconChoice("calendar", Res.string.projects_icon_symbol_calendar),
            IconChoice("clock.fill", Res.string.projects_icon_symbol_clock),
            IconChoice("book.fill", Res.string.projects_icon_symbol_book),
            IconChoice("graduationcap.fill", Res.string.projects_icon_symbol_education),
        ),
    ),
    IconSection(
        Res.string.projects_icon_section_technology,
        listOf(
            IconChoice("globe", Res.string.projects_icon_symbol_globe),
            IconChoice("chevron.left.forwardslash.chevron.right", Res.string.projects_icon_symbol_code),
            IconChoice("terminal.fill", Res.string.projects_icon_symbol_terminal),
            IconChoice("cpu.fill", Res.string.projects_icon_symbol_cpu),
            IconChoice("server.rack", Res.string.projects_icon_symbol_server),
            IconChoice("ant.fill", Res.string.projects_icon_symbol_bug),
            IconChoice("hammer.fill", Res.string.projects_icon_symbol_hammer),
            IconChoice("wrench.and.screwdriver.fill", Res.string.projects_icon_symbol_tools),
            IconChoice("shield.fill", Res.string.projects_icon_symbol_shield),
            IconChoice("atom", Res.string.projects_icon_symbol_atom),
            IconChoice("gamecontroller.fill", Res.string.projects_icon_symbol_game),
        ),
    ),
    IconSection(
        Res.string.projects_icon_section_media,
        listOf(
            IconChoice("music.note", Res.string.projects_icon_symbol_music),
            IconChoice("headphones", Res.string.projects_icon_symbol_headphones),
            IconChoice("camera.fill", Res.string.projects_icon_symbol_camera),
            IconChoice("photo.fill", Res.string.projects_icon_symbol_photo),
            IconChoice("film.fill", Res.string.projects_icon_symbol_film),
            IconChoice("paintbrush.fill", Res.string.projects_icon_symbol_paintbrush),
            IconChoice("bubble.left.and.bubble.right.fill", Res.string.projects_icon_symbol_chat),
            IconChoice("envelope.fill", Res.string.projects_icon_symbol_mail),
            IconChoice("bell.fill", Res.string.projects_icon_symbol_bell),
            IconChoice("paperplane.fill", Res.string.projects_icon_symbol_paperplane),
        ),
    ),
    IconSection(
        Res.string.projects_icon_section_leisure,
        listOf(
            IconChoice("cross.case.fill", Res.string.projects_icon_symbol_health),
            IconChoice("figure.run", Res.string.projects_icon_symbol_run),
            IconChoice("dumbbell.fill", Res.string.projects_icon_symbol_dumbbell),
            IconChoice("fork.knife", Res.string.projects_icon_symbol_food),
            IconChoice("cup.and.saucer.fill", Res.string.projects_icon_symbol_coffee),
            IconChoice("airplane", Res.string.projects_icon_symbol_airplane),
            IconChoice("car.fill", Res.string.projects_icon_symbol_car),
        ),
    ),
    IconSection(
        Res.string.projects_icon_section_nature,
        listOf(
            IconChoice("leaf.fill", Res.string.projects_icon_symbol_leaf),
            IconChoice("pawprint.fill", Res.string.projects_icon_symbol_paw),
            IconChoice("sun.max.fill", Res.string.projects_icon_symbol_sun),
            IconChoice("flame.fill", Res.string.projects_icon_symbol_flame),
            IconChoice("cloud.fill", Res.string.projects_icon_symbol_cloud),
            IconChoice("house.fill", Res.string.projects_icon_symbol_house),
            IconChoice("building.2.fill", Res.string.projects_icon_symbol_buildings),
            IconChoice("map.fill", Res.string.projects_icon_symbol_map),
        ),
    ),
)
