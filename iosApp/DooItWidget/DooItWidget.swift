import WidgetKit
import SwiftUI
import SQLite3
import Shared
import os
import AppIntents


struct Provider: TimelineProvider {
    let repository = WidgetRepository(database: WidgetDatabaseHelper.shared.getDatabase())
    let logger = Logger(subsystem: "com.garam.todolist.widget", category: "WidgetTimeline")
    // App Group ID를 입력하세요
    let appGroupDefaults = UserDefaults(suiteName: "group.com.garam.todolist")

    func placeholder(in context: Context) -> SimpleEntry {
        SimpleEntry(date: Date(), todos: [])
    }

    func getSnapshot(in context: Context, completion: @escaping (SimpleEntry) -> ()) {
        let entry = SimpleEntry(date: Date(), todos: [])
        completion(entry)
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> ()) {
        Task {
            do {
                let uid = appGroupDefaults?.string(forKey: "firebase_uid") ?? ""

                var todos: [Todo] = []
                
                print(uid)

                // 2. UID가 있을 때만 Kotlin 함수 호출
                if !uid.isEmpty {
                    todos = try await repository.getWidgetData(uid: uid)
                    
                    let today = todayLocalDate()
                    
                    let todayTodoList = ParseRptRuleKt.filterTodosByDate(todos: todos, targetDate: today)
                    
                    logger.info("🔵 DB에서 가져온 오늘 일정 개수: \(todayTodoList.count)개")
                    
                    let entry = SimpleEntry(date: Date(), todos: todayTodoList)
                    
                    print(todos)

                    // 4. 위젯 갱신 주기 (예: 1시간)
                    let nextUpdate = Calendar.current.date(byAdding: .hour, value: 1, to: Date())!
                    let timeline = Timeline(entries: [entry], policy: .after(nextUpdate))

                    completion(timeline)
                }

                // 3. 데이터를 Entry에 담기


            } catch {
                print("위젯 데이터 로드 실패: \(error)")
                let entry = SimpleEntry(date: Date(), todos: [])
                completion(Timeline(entries: [entry], policy: .atEnd))
            }
        }
    }
}

struct SimpleEntry: TimelineEntry {
    let date: Date
    let todos: [Todo] // 알려주신 Kotlin Data Class
}

// 위젯 UI
struct ScheduleWidgetEntryView : View {
    var entry: Provider.Entry
   
    var todoEntry :[Todo] { entry.todos.filter { $0.categoryId != nil } }
    var planEntry :[Todo] { entry.todos.filter { $0.categoryId == nil } }
    
    var body: some View {
            VStack(alignment: .leading, spacing: 10) {

                // 상단 헤더
                HStack {
                    Text(formattedDate() + " 오늘")
                        .font(.system(size: 13, weight: .semibold))

                    Spacer()

//                    Image(systemName: "arrow.clockwise")
//                        .foregroundColor(.gray)

                }
                
                HStack(alignment: .top, spacing: 16) {
                    
                    VStack(alignment: .leading, spacing: 10)  {
                        

                        Text("할일 \(todoEntry.count)")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(.gray)
                        
                        // Todo 리스트
                        ForEach(todoEntry.prefix(3), id: \.id) { todo in
                            HStack(spacing: 12) {
                                ZStack {
                                    
                                    statusView(todo)
                                    
                                }
                                
                                Text(todo.title)
                                    .font(.system(size: 12))
                            }
                        }
                    }.frame(maxWidth: .infinity, alignment: .leading)
                    
                    Divider()
                        .frame(width: 1)
                        .background(Color.gray.opacity(0.3))
                    
                    VStack(alignment: .leading, spacing: 10) {
                        
                        
                        Text("일정 \(planEntry.count)")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(.gray)
                        
                        // Todo 리스트
                        ForEach(planEntry.prefix(3), id: \.id) { todo in
                            HStack(spacing: 12) {
                                ZStack {
                                    planIconView(todo)
                                }
                                
                                Text(todo.title)
                                    .font(.system(size: 12))
                            }
                        }
                    }.frame(maxWidth: .infinity, alignment: .leading)
                }
                
                Spacer()
            }
            .containerBackground(for: .widget) {
                Color(.systemGray6)
            }
    
        }
    
    
    private func formattedDate() -> String {
            let formatter = DateFormatter()
            formatter.dateFormat = "M월 d일 EEE"
            formatter.locale = Locale(identifier: "ko_KR")
            return formatter.string(from: Date())
        }
    
    @ViewBuilder
    func statusView(_ todo: Todo) -> some View {
        
//        let sta = todo.status?.value(forKey: String)
        let todoStatus = todo.statusForDate(date: todayLocalDate())
        
//        switch todo.status?.value(forKey: todoStatus) {
        switch todoStatus {
                        
        case .none:
            Image("none_icon")

        case .completed:
            Image("completed_icon")

        case .inProgress:
            Image("progress_icon")


            
        default:
            Image("none_icon")
        }
    }

    @ViewBuilder
    func planIconView(_ todo: Todo) -> some View {
        
        let todoIcon = todo.icon
        
        switch todoIcon {
            
        case .home:
            Image("todo_icon_home")
            
        case .healthCross:
            Image("todo_icon_health_cross")
            
        case .pills:
            Image("todo_icon_pills")
            
        case .cafe:
            Image("todo_icon_cafe")
            
        case .restaurant:
            Image("todo_icon_restaurant")

        case .drink:
            Image("todo_icon_drink")
            
        case .favorite:
            Image("todo_icon_favorite")
            
        case .strawberryCake:
            Image("todo_icon_strawberry_cake")

        case .gift:
            Image("todo_icon_gift")
            
        case .music:
            Image("todo_icon_music")
            
        case .piggyBankSlot:
            Image("todo_icon_piggy_bank_slot")
            
        case .receipt:
            Image("todo_icon_receipt")
            
        case .bookmark:
            Image("todo_icon_bookmark")
            
        case .flag:
            Image("todo_icon_flag")
            
        case .portfolio:
            Image("todo_icon_portfolio")
            
        case .document:
            Image("todo_icon_document")
            
        case .cyclist:
            Image("todo_icon_cyclist")

        case .tennis:
            Image("todo_icon_tennis")
            
        case .plane:
            Image("todo_icon_plane")
            
        case .car:
            Image("todo_icon_car")
            
        case .campsite:
            Image("todo_icon_campsite")
            
        case .lightning:
            Image("todo_icon_lightning")

        case .cross:
            Image("todo_icon_cross")

            
        default:
            Image("todo_icon_home")
            
        }
        
        
        
    }

}

@main
struct DooItWidget: Widget {
    // 위젯을 식별하는 고유한 문자열 ID입니다.
    let kind: String = "DooItWidget3"

    // 위젯의 형태를 정의하는 부분입니다.
    var body: some WidgetConfiguration {
        // StaticConfiguration: 사용자가 따로 설정(예: 주식 종목 선택 등)을 하지 않는 기본 위젯일 때 사용합니다.
        StaticConfiguration(kind: kind, provider: Provider()) { entry in
            // 아까 만들어둔 위젯 UI 뷰를 여기에 연결합니다!
            ScheduleWidgetEntryView(entry: entry)
        }
        .configurationDisplayName("오늘의 할 일") // 아이폰에서 위젯을 추가할 때 보이는 이름
        .description("오늘 등록된 일정을 빠르게 확인하세요.") // 위젯 추가 화면에 보이는 설명
        // (선택) 지원할 위젯 크기 설정 (작은 사각형, 중간 직사각형 등)
        .supportedFamilies([.systemMedium])
    }
}

func todayLocalDate() -> Kotlinx_datetimeLocalDate {
    let now = Date()
    let calendar = Calendar.current

    let year = calendar.component(.year, from: now)
    let month = calendar.component(.month, from: now)
    let day = calendar.component(.day, from: now)

    return Kotlinx_datetimeLocalDate(
        year: Int32(year),
        month: Int32(month),
        day: Int32(day)
    )
}

struct RefreshWidgetIntent: AppIntent {

    static var title: LocalizedStringResource = "Refresh Widget"

    func perform() async throws -> some IntentResult {

        WidgetCenter.shared.reloadAllTimelines()
        return .result()
    }
}

enum WidgetTodoStatus {
    case notStarted
    case inProgress
    case done
}
