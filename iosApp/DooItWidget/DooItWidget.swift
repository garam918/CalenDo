import WidgetKit
import SwiftUI
import SQLite3
import Shared
import os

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
                // 1. App Group 저장소에서 UID 가져오기
                let uid = "YRDUJRbnLTaA9X8Jc1peXvgzuCu2"
                //appGroupDefaults?.string(forKey: "widget_user_uid") ?? ""

                var todos: [Todo] = []
                
                print(uid)

                // 2. UID가 있을 때만 Kotlin 함수 호출
                if !uid.isEmpty {
                    todos = try await repository.getWidgetData(uid: uid)
                    logger.info("🔵 DB에서 가져온 일정 개수: \(todos.count)개")
                    
                    let entry = SimpleEntry(date: Date(), todos: todos)
                    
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
    
//    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> ()) {
//            Task {
//                do {
//                    let uid = "YRDUJRbnLTaA9X8Jc1peXvgzuCu2"
//                    var swiftTodos: [SwiftTodo] = [] // 순수 Swift 배열로 준비
//
//                    var kotlinTodos : [Todo] = []
//                    
//                    if !uid.isEmpty {
//                        // 1. Kotlin 함수 호출 (데이터 20개 가져옴)
//                        kotlinTodos = try await repository.getWidgetData(uid: uid)
//
//                        print("🔵 DB에서 가져온 일정 개수: \(kotlinTodos.count)개")
//                        
//                        // 💡 2. 핵심 해결 로직: Kotlin 객체를 순수 Swift 객체로 변환(Mapping)합니다.
//                        swiftTodos = kotlinTodos.map { kTodo in
//                            SwiftTodo(
//                                id: kTodo.id,
//                                title: kTodo.title,
//                                color: kTodo.color
//                            )
//                        }
//                    }
//
//                    let entry = SimpleEntry(date: Date(), todos: swiftTodos)
//                    let nextUpdate = Calendar.current.date(byAdding: .hour, value: 1, to: Date())!
//                    let timeline = Timeline(entries: [entry], policy: .after(nextUpdate))
//
//                    print("🟢 렌더링 준비 완료! 화면 업데이트 요청")
//                    completion(timeline)
//
//                } catch {
//                    print("위젯 데이터 로드 실패: \(error)")
//                    let entry = SimpleEntry(date: Date(), todos: [])
//                    completion(Timeline(entries: [entry], policy: .atEnd))
//                }
//            }
//        }
}

struct SimpleEntry: TimelineEntry {
    let date: Date
    let todos: [Todo] // 알려주신 Kotlin Data Class
}

struct SwiftTodo: Identifiable {
    let id: String
    let title: String
    let color: String?
}

//struct SimpleEntry: TimelineEntry {
//    let date: Date
//    let todos: [SwiftTodo] // 💡 2. Kotlin 모델이 아닌 방금 만든 Swift 모델을 사용합니다!
//}

// 위젯 UI
struct ScheduleWidgetEntryView : View {
    var entry: Provider.Entry

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("나의 일정")
                .font(.headline)
            
            if entry.todos.isEmpty {
                Text("등록된 일정이 없습니다.")
                    .font(.caption)
                    .foregroundColor(.gray)
            } else {

                ForEach(entry.todos, id: \.id) { todo in
                    HStack {
                        // Kotlin에서 nullable인 필드는 Swift에서 Optional이므로 안전하게 unwrapping 필요
//                        if let colorStr = todo.color {
//                            Circle()
//                                .fill(.blue) // Color 변환 로직 필요
//                                .frame(width: 8, height: 8)
//                        }
                        
                        Text(todo.title)
                            .font(.body)
//                            .lineLimit(1)
                    }
                }
            }
        }
        .padding()
        .containerBackground(for: .widget) {
             Color(UIColor.systemBackground) // 라이트/다크 모드에 맞춰 자동으로 변하는 기본 배경색
        }
    }
}

@main
struct DooItWidget: Widget {
    // 위젯을 식별하는 고유한 문자열 ID입니다.
    let kind: String = "DooItWidget2"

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

#Preview(as: .systemMedium) {
    DooItWidget()
} timeline: {
    SimpleEntry(date: .now, todos: [
        Todo(
            id: "mock_id_1",
            categoryId: nil,
            title: "위젯 UI 다듬기",
            startDate: "2026-02-25",
            endDate: "2026-02-25",
            repeatRule: nil,
            status: nil,
            priority: true,
            memo: "미리보기를 위한 임시 데이터입니다.",
            icon: nil,
            color: "#FF5733",
            startTime: "10:00",
            index: nil,
            savedTime: 0
        )

    ])
}
